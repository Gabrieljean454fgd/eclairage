import Foundation

/// Écrivain ZIP « stocké » (sans compression), en flux, avec progression octet par octet.
/// Terrain 02/12 : l'export iPhone passait par NSFileCoordinator.forUploading sur le fil principal : l'écran se figeait sans rien afficher.
/// Ici : lecture par blocs de 1 Mo, descripteur de données (CRC et tailles écrits après les octets), aucune limite mémoire.
/// Limite : fichiers < 4 Go (ZIP classique), largement suffisant pour une visite (quelques centaines de Mo).
final class ZipStoreWriter {
    private let handle: FileHandle
    private var offset: UInt64 = 0
    private struct Entry { let name: String; let crc: UInt32; let size: UInt32; let offset: UInt32; let time: UInt16; let date: UInt16 }
    private var entries: [Entry] = []

    private static let crcTable: [UInt32] = (0..<256).map { i -> UInt32 in
        var c = UInt32(i)
        for _ in 0..<8 { c = (c & 1) != 0 ? (0xEDB88320 ^ (c >> 1)) : (c >> 1) }
        return c
    }

    init(url: URL) throws {
        FileManager.default.createFile(atPath: url.path, contents: nil)
        handle = try FileHandle(forWritingTo: url)
    }

    private func put16(_ v: UInt16, _ d: inout Data) { d.append(UInt8(v & 0xFF)); d.append(UInt8(v >> 8)) }
    private func put32(_ v: UInt32, _ d: inout Data) { for s in stride(from: 0, to: 32, by: 8) { d.append(UInt8((v >> UInt32(s)) & 0xFF)) } }

    private func dos(_ date: Date) -> (UInt16, UInt16) {
        let c = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        // expressions décomposées : en une ligne, le compilateur Swift abandonnait (« unable to type-check »)
        let year: Int = max(1980, c.year ?? 1980)
        let hour: Int = c.hour ?? 0
        let minute: Int = c.minute ?? 0
        let second: Int = c.second ?? 0
        let month: Int = c.month ?? 1
        let day: Int = c.day ?? 1
        let hm: Int = (hour << 11) | (minute << 5)
        let time: Int = hm | (second / 2)
        let ym: Int = ((year - 1980) << 9) | (month << 5)
        let d: Int = ym | day
        return (UInt16(time), UInt16(d))
    }

    private func write(_ d: Data) throws { try handle.write(contentsOf: d); offset += UInt64(d.count) }

    /// Ajoute [file] sous le nom [name] ; [progress] reçoit le nombre d'octets de données écrits depuis le début du fichier.
    func add(name: String, file: URL, progress: (Int64) -> Void) throws {
        let attrs = try FileManager.default.attributesOfItem(atPath: file.path)
        let fsize = (attrs[.size] as? NSNumber)?.uint64Value ?? 0
        guard fsize < 0xFFFF_FFFF, offset < 0xFFFF_FFFF else { throw CocoaError(.fileWriteOutOfSpace) }
        let (time, date) = dos((attrs[.modificationDate] as? Date) ?? Date())
        let nameData = Data(name.utf8)
        let start = UInt32(offset)
        var h = Data()
        put32(0x04034b50, &h); put16(20, &h); put16(0x0808, &h); put16(0, &h)   // version, drapeaux (descripteur + UTF-8), stocké
        put16(time, &h); put16(date, &h); put32(0, &h); put32(0, &h); put32(0, &h)  // CRC et tailles : dans le descripteur
        put16(UInt16(nameData.count), &h); put16(0, &h)
        h.append(nameData)
        try write(h)
        var crc: UInt32 = 0xFFFF_FFFF
        var size: UInt32 = 0
        let reader = try FileHandle(forReadingFrom: file)
        defer { try? reader.close() }
        while true {
            let chunk = try autoreleasepool { try reader.read(upToCount: 1 << 20) } ?? Data()
            if chunk.isEmpty { break }
            chunk.withUnsafeBytes { (p: UnsafeRawBufferPointer) in
                for b in p { crc = Self.crcTable[Int((crc ^ UInt32(b)) & 0xFF)] ^ (crc >> 8) }
            }
            try write(chunk)
            size += UInt32(chunk.count)
            progress(Int64(size))
        }
        crc ^= 0xFFFF_FFFF
        var dd = Data()
        put32(0x08074b50, &dd); put32(crc, &dd); put32(size, &dd); put32(size, &dd)
        try write(dd)
        entries.append(Entry(name: name, crc: crc, size: size, offset: start, time: time, date: date))
    }

    func finish() throws {
        let cdStart = UInt32(offset)
        var cd = Data()
        for e in entries {
            let n = Data(e.name.utf8)
            put32(0x02014b50, &cd); put16(20, &cd); put16(20, &cd); put16(0x0808, &cd); put16(0, &cd)
            put16(e.time, &cd); put16(e.date, &cd); put32(e.crc, &cd); put32(e.size, &cd); put32(e.size, &cd)
            put16(UInt16(n.count), &cd); put16(0, &cd); put16(0, &cd); put16(0, &cd); put16(0, &cd); put32(0, &cd); put32(e.offset, &cd)
            cd.append(n)
        }
        try write(cd)
        var end = Data()
        put32(0x06054b50, &end); put16(0, &end); put16(0, &end)
        put16(UInt16(entries.count), &end); put16(UInt16(entries.count), &end)
        put32(UInt32(cd.count), &end); put32(cdStart, &end); put16(0, &end)
        try write(end)
        try handle.close()
    }
}
