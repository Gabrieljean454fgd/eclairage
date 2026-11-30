package app.lumisite.core.export

import app.lumisite.core.model.ImuSample
import app.lumisite.core.time.Stamp
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * v176f F2: IMU of an export as raw/imu.csv.gz (one CSV line per sample, gzip). Same samples as the journal, only the
 * encoding changes: 30 min of IMU go from ~60 MB of NDJSON to a few MB. The values keep their float text form.
 */
object ImuCsv {
    const val PATH = "raw/imu.csv.gz"
    const val LEGACY_PATH = "raw/imu.ndjson"
    const val MAX_VALUES = 6
    val HEADER = "t_mono_ns,utc_ms,time_base_id,sensor_ns,sensor_type,sensor_name,accuracy," + (0 until MAX_VALUES).joinToString(",") { "v$it" }

    private fun quote(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun line(s: ImuSample): String = buildString {
        append(s.t.monotonicNs).append(',').append(s.t.utcEpochMs).append(',').append(quote(s.t.timeBaseId)).append(',')
        append(s.t.sensorNs ?: "").append(',').append(s.sensorType).append(',').append(quote(s.sensorName)).append(',').append(s.accuracy)
        for (i in 0 until MAX_VALUES) { append(','); s.values.getOrNull(i)?.let { append(it) } }
    }

    /** CSV fields with RFC 4180 quotes. */
    fun split(l: String): List<String> {
        val out = ArrayList<String>(); val cur = StringBuilder(); var q = false; var i = 0
        while (i < l.length) {
            val c = l[i]
            when {
                q && c == '"' && i + 1 < l.length && l[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> q = !q
                c == ',' && !q -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString()
        return out
    }

    fun parse(l: String): ImuSample? = runCatching {
        val f = split(l)
        require(f.size >= 7)
        ImuSample(Stamp(f[1].toLong(), f[0].toLong(), f[2], f[3].ifEmpty { null }?.toLong()), f[4].toInt(), f[5], f.drop(7).filter { it.isNotEmpty() }.map { it.toFloat() }, f[6].toInt())
    }.getOrNull()

    /** NDJSON journal copy → raw/imu.csv.gz (unreadable lines are left out; their numbers stay in the manifest integrity). */
    fun convert(ndjson: java.io.File, gz: java.io.File) {
        java.util.zip.GZIPOutputStream(gz.outputStream().buffered(64 * 1024), 64 * 1024).bufferedWriter().use { w ->
            w.write(HEADER); w.write("\n")
            ndjson.bufferedReader().useLines { seq -> seq.forEach { l ->
                if (l.isBlank()) return@forEach
                runCatching { app.lumisite.core.journal.LumiJson.decodeFromString(ImuSample.serializer(), l) }.getOrNull()?.let { w.write(line(it)); w.write("\n") }
            } }
        }
    }

    /** Samples of a raw/imu.csv.gz stream (header skipped); unreadable lines are reported by their 1-based data line number. */
    fun read(input: InputStream): Pair<List<ImuSample>, List<Int>> {
        val items = ArrayList<ImuSample>(); val bad = ArrayList<Int>(); var n = 0
        GZIPInputStream(input, 64 * 1024).bufferedReader().useLines { seq -> seq.drop(1).forEach { l -> if (l.isEmpty()) return@forEach; n++; parse(l)?.let(items::add) ?: bad.add(n) } }
        return items to bad
    }
}
