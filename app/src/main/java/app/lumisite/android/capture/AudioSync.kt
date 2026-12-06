package app.lumisite.android.capture

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import app.lumisite.core.model.AudioDetection
import app.lumisite.core.sync.Chirp
import app.lumisite.core.sync.IdFrame
import app.lumisite.core.sync.MultiChirp
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Acoustic sync round (docs/SYNC_ACOUSTIQUE.md). Every device records a window of microphone audio, plays its own
 * chirp + identification frame at a random instant, then detects all chirps by cross-correlation. Frame indices are
 * mapped to the monotonic clock via AudioRecord.getTimestamp(TIMEBASE_BOOTTIME) when available. Propagation delay
 * (~2.9 ms/m) and device input latency are not compensated. Not validated on real hardware yet.
 */
object AudioSync {
    private const val RATE = Chirp.DEFAULT_SAMPLE_RATE
    const val WINDOW_MS = 12_000
    const val EMIT_MIN_MS = 1_000
    const val EMIT_MAX_MS = 10_000

    /** UNPROCESSED is only used when the device declares it (otherwise MIC, with its processing). */
    @Volatile private var appCtx: android.content.Context? = null

    /**
     * Le haut-parleur doit sonner (retour terrain du 06/12) : téléphone en silencieux ou vibreur → mode normal ; volume média
     * trop bas → relevé à 70 %, puis remis à sa valeur après le chirp. Sans le droit « Ne pas déranger », le passage en normal
     * peut être refusé : le volume média seul est alors ajusté. Retourne le volume média à restaurer (ou null).
     */
    private fun makeAudible(): Int? {
        val am = appCtx?.getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return null
        runCatching { if (am.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL) am.ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL }
        return runCatching {
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC); val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            val want = (max * 0.7).toInt()
            if (am.isStreamMute(android.media.AudioManager.STREAM_MUSIC)) am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_UNMUTE, 0)
            if (cur < want) { am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, want, 0); cur } else null
        }.getOrNull()
    }

    fun unprocessedSupported(ctx: android.content.Context): Boolean {
        appCtx = ctx.applicationContext // appelée avant chaque tour : le contexte sert à makeAudible()
        return unprocessedSupportedImpl(ctx)
    }

    private fun unprocessedSupportedImpl(ctx: android.content.Context): Boolean = Build.VERSION.SDK_INT >= 24 &&
        (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager)
            .getProperty(android.media.AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"

    data class Heard(val eventMonotonicNs: Long, val detection: AudioDetection, val emitterHex: String?, val counter: Int?, val frameOk: Boolean)
    /** [phasesMs]: duration of each phase (micro opening, listening window, WAV writing, detection). */
    data class Round(val heard: List<Heard>, val emitWriteNs: Long?, val phasesMs: Map<String, Long> = emptyMap())

    @SuppressLint("MissingPermission")
    fun round(windowMs: Int, emitAfterMs: Int, ownId: Int, counter: Int, recordingFile: File?, unprocessed: Boolean): Round {
        val t0 = SystemClock.elapsedRealtime()
        val n = RATE * windowMs / 1000
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.UNPROCESSED.takeIf { unprocessed && Build.VERSION.SDK_INT >= 24 } ?: MediaRecorder.AudioSource.MIC,
            RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE))
        check(rec.state == AudioRecord.STATE_INITIALIZED) { "micro indisponible" }
        val pcm = ShortArray(n)
        var emitWriteNs: Long? = null
        var tsFrame: Long? = null; var tsNs: Long? = null; var tsBase: String? = null
        rec.startRecording()
        val tOpen = SystemClock.elapsedRealtime()
        val startMono = SystemClock.elapsedRealtimeNanos()
        val emitter = Thread { Thread.sleep(emitAfterMs.toLong()); emitWriteNs = play(IdFrame.signal(ownId, counter)) }.apply { start() }
        var read = 0
        while (read < n) {
            val r = rec.read(pcm, read, minOf(4096, n - read))
            if (r <= 0) break
            read += r
            if (tsFrame == null && Build.VERSION.SDK_INT >= 24) {
                val ts = AudioTimestamp()
                if (rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_BOOTTIME) == AudioRecord.SUCCESS) {
                    tsFrame = ts.framePosition; tsNs = ts.nanoTime; tsBase = "TIMEBASE_BOOTTIME"
                }
            }
        }
        rec.stop(); rec.release()
        emitter.join()
        val tListen = SystemClock.elapsedRealtime()
        recordingFile?.let { writeWav(it, pcm, read) }
        val tWav = SystemClock.elapsedRealtime()
        val signal = FloatArray(read) { pcm[it] / 32768f }
        val heard = MultiChirp.detectAll(signal, Chirp.generate(), RATE).map { h ->
            val d = h.detection; val f = h.frame?.takeIf { it.ok }
            val eventNs = if (tsFrame != null && tsNs != null) tsNs!! + (d.index - tsFrame!!) * 1_000_000_000L / RATE
            else startMono + d.index * 1_000_000_000L / RATE
            Heard(eventNs, AudioDetection(
                RATE, Chirp.DEFAULT_F0, Chirp.DEFAULT_F1, Chirp.DEFAULT_DURATION_MS, d.index.toLong(), d.score, d.noiseFloor,
                tsFrame, tsNs, tsBase ?: "NONE (fallback: startRecording time)",
                if (f?.emitterId == ownId) emitWriteNs else null, recordingFile?.name, f?.hex, f?.counter, h.frame?.ok,
            ), f?.hex, f?.counter, f != null)
        }
        val tDetect = SystemClock.elapsedRealtime()
        return Round(heard, emitWriteNs, linkedMapOf("ouverture_micro" to tOpen - t0, "ecoute_fenetre" to tListen - tOpen, "ecriture_wav" to tWav - tListen, "detection" to tDetect - tWav))
    }

    /** Plays the signal; returns monotonic ns when play() was called (not the acoustic emission instant). */
    private fun play(signal: FloatArray): Long {
        val pcm = ShortArray(signal.size) { (signal[it] * 0.9f * Short.MAX_VALUE).toInt().toShort() }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        track.write(pcm, 0, pcm.size)
        val restore = makeAudible()
        val t = SystemClock.elapsedRealtimeNanos()
        track.play()
        Thread.sleep(signal.size * 1000L / RATE + 200)
        track.release()
        restore?.let { v -> runCatching { (appCtx?.getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager)?.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, v, 0) } }
        return t
    }

    private fun writeWav(f: File, pcm: ShortArray, n: Int) {
        val data = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN).apply { for (i in 0 until n) putShort(pcm[i]) }.array()
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + data.size); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(RATE); putInt(RATE * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(data.size)
        }.array()
        f.outputStream().use { it.write(h); it.write(data) }
    }
}
