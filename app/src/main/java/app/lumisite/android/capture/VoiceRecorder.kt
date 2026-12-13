package app.lumisite.android.capture

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Sauvegarde continue du micro du téléphone maître (09/12) : la voix sert de secours et, plus tard, de description des objets.
 * Des segments de [SEGMENT_S] secondes dans `<session>/voix/` : `voix_001.wav.part` pendant l'écriture (jamais copié par le miroir,
 * l'en-tête WAV est remis à jour toutes les 5 s, donc lisible même après un arrêt brutal), renommé `voix_001.wav` à la fermeture,
 * avec `voix_001.json` (début en horloge monotone, heure UTC, trames écrites). Chaque reprise ouvre de nouveaux segments, sans jamais
 * en fusionner deux. Tout échec (permission, micro occupé, disque plein) est consigné par [log] et la session continue.
 */
class VoiceRecorder(private val dir: File, private val log: (String) -> Unit) {
    @Volatile private var on = false
    private var thread: Thread? = null

    fun start() {
        if (on) return
        on = true
        val t = Thread({ runCatching { loop() }.onFailure { log("voix : arrêt (${it.message})") } }, "lumisite-voix").apply { isDaemon = true }
        thread = t; t.start()
    }

    /** Ferme le segment en cours (bloque au plus 3 s, jamais sur le fil principal à cause d'une E/S longue : le segment est déjà sur disque). */
    fun stop() { on = false; thread?.join(3000); thread = null }

    @SuppressLint("MissingPermission")
    private fun loop() {
        if (!dir.isDirectory && !dir.mkdirs()) { log("voix : dossier impossible à créer"); return }
        if (dir.usableSpace < MIN_FREE_BYTES) { log("voix : moins de 300 Mo libres, enregistrement non démarré"); return }
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE))
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); log("voix : micro indisponible"); return }
        var index = nextIndex()
        try {
            rec.startRecording()
            val buf = ByteArray(RATE / 5 * 2)
            while (on) {
                val name = "voix_%03d".format(index++)
                writeSegment(rec, buf, name)
                if (dir.usableSpace < MIN_FREE_BYTES / 3) { log("voix : disque presque plein, enregistrement arrêté"); break }
            }
        } finally { runCatching { rec.stop() }; rec.release() }
    }

    private fun nextIndex(): Int = (dir.listFiles().orEmpty().mapNotNull { Regex("voix_(\\d+)").find(it.name)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0) + 1

    private fun writeSegment(rec: AudioRecord, buf: ByteArray, name: String) {
        val part = File(dir, "$name.wav.part")
        val startMono = SystemClock.elapsedRealtimeNanos(); val startUtc = System.currentTimeMillis()
        var tsBase = "MONOTONE_AU_DEMARRAGE_DU_SEGMENT"; var tsFrame = -1L; var tsNs = -1L
        var bytes = 0L
        RandomAccessFile(part, "rw").use { out ->
            out.setLength(0); out.write(header(0))
            var lastHeader = SystemClock.elapsedRealtime()
            while (on && bytes < SEGMENT_S * RATE * 2L) {
                val n = rec.read(buf, 0, buf.size)
                if (n < 0) { log("voix : lecture micro interrompue ($n)"); on = false; break }
                if (n == 0) continue
                out.write(buf, 0, n); bytes += n
                if (tsFrame < 0 && Build.VERSION.SDK_INT >= 24) {
                    val ts = AudioTimestamp()
                    if (rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_BOOTTIME) == AudioRecord.SUCCESS) { tsFrame = ts.framePosition; tsNs = ts.nanoTime; tsBase = "TIMEBASE_BOOTTIME" }
                }
                if (SystemClock.elapsedRealtime() - lastHeader >= 5000) {
                    val pos = out.filePointer; out.seek(0); out.write(header(bytes)); out.seek(pos); lastHeader = SystemClock.elapsedRealtime()
                }
            }
            out.seek(0); out.write(header(bytes))
        }
        if (bytes == 0L) { part.delete(); return }
        val wav = File(dir, "$name.wav")
        if (!part.renameTo(wav)) { log("voix : renommage impossible de ${part.name}"); return }
        File(dir, "$name.json").writeText(
            "{\"fichier\":\"${wav.name}\",\"taux_hz\":$RATE,\"trames\":${bytes / 2},\"debut_monotone_ns\":$startMono,\"debut_utc_ms\":$startUtc," +
                "\"base_de_temps\":\"$tsBase\",\"trame_reference\":$tsFrame,\"instant_reference_ns\":$tsNs}\n")
        log("voix : ${wav.name} (${bytes / 2 / RATE} s)")
    }

    private fun header(data: Long): ByteArray = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt((36 + data).toInt()); put("WAVE".toByteArray()); put("fmt ".toByteArray())
        putInt(16); putShort(1); putShort(1); putInt(RATE); putInt(RATE * 2); putShort(2); putShort(16)
        put("data".toByteArray()); putInt(data.toInt())
    }.array()

    companion object {
        const val RATE = 16_000
        const val SEGMENT_S = 300
        const val MIN_FREE_BYTES = 300L * 1024 * 1024
    }
}
