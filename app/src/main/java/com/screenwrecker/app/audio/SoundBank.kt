package com.screenwrecker.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.screenwrecker.app.core.audio.SoundSynth
import com.screenwrecker.app.core.audio.SoundSynth.Sfx
import com.screenwrecker.app.core.audio.WavWriter
import java.io.File
import java.util.EnumMap
import kotlin.concurrent.thread

/**
 * Synthesizes every effect to a WAV in the cache on first use (see [SoundSynth]) and plays them
 * through SoundPool. Playing a sound that has not finished loading is silently skipped.
 */
class SoundBank(context: Context, var enabled: Boolean) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(14)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids = EnumMap<Sfx, Int>(Sfx::class.java)
    private val loaded = HashSet<Int>()
    private val lastPlay = EnumMap<Sfx, Long>(Sfx::class.java)

    @Volatile
    private var released = false

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) synchronized(loaded) { loaded += sampleId }
        }
        val dir = File(context.cacheDir, "sfx/v$SYNTH_VERSION")
        thread(name = "sfx-synth", isDaemon = true) {
            try {
                dir.mkdirs()
                for (sfx in Sfx.entries) {
                    if (released) return@thread
                    val f = File(dir, "${sfx.name.lowercase()}.wav")
                    if (!f.exists() || f.length() <= WavWriter.HEADER_SIZE) {
                        val tmp = File(dir, f.name + ".tmp")
                        tmp.writeBytes(WavWriter.encode(SoundSynth.render(sfx), SoundSynth.SAMPLE_RATE))
                        tmp.renameTo(f)
                    }
                    val id = pool.load(f.absolutePath, 1)
                    synchronized(ids) { ids[sfx] = id }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Sound synthesis failed; continuing silently", e)
            }
        }
    }

    /**
     * Plays [sfx]. [minGapMs] drops repeats closer than that, so swarms and rapid fire do not
     * flood the mixer. Returns the stream id, or 0.
     */
    fun play(sfx: Sfx, volume: Float = 1f, rate: Float = 1f, minGapMs: Long = 0L, loop: Boolean = false): Int {
        if (!enabled || released) return 0
        val now = System.currentTimeMillis()
        if (minGapMs > 0) {
            val last = lastPlay[sfx] ?: 0L
            if (now - last < minGapMs) return 0
        }
        val id = synchronized(ids) { ids[sfx] } ?: return 0
        if (synchronized(loaded) { id !in loaded }) return 0
        lastPlay[sfx] = now
        val v = volume.coerceIn(0f, 1f)
        return pool.play(id, v, v, 1, if (loop) -1 else 0, rate.coerceIn(0.5f, 2f))
    }

    fun setRate(streamId: Int, rate: Float) {
        if (streamId != 0) pool.setRate(streamId, rate.coerceIn(0.5f, 2f))
    }

    /** Spec 007: the fire crackle gets louder as more of the glass burns. */
    fun setVolume(streamId: Int, volume: Float) {
        if (streamId != 0) {
            val v = volume.coerceIn(0f, 1f)
            pool.setVolume(streamId, v, v)
        }
    }

    fun stop(streamId: Int) {
        if (streamId != 0) pool.stop(streamId)
    }

    fun release() {
        released = true
        pool.release()
    }

    private companion object {
        const val TAG = "SoundBank"
        /** Bump when a recipe in SoundSynth changes so cached WAVs are rebuilt. */
        const val SYNTH_VERSION = 1
    }
}
