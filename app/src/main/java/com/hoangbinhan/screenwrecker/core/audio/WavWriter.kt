package com.hoangbinhan.screenwrecker.core.audio

import java.io.ByteArrayOutputStream

/** Encodes mono float samples as a 16-bit PCM WAV file. */
object WavWriter {
    const val HEADER_SIZE = 44

    fun encode(samples: FloatArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val out = ByteArrayOutputStream(HEADER_SIZE + dataSize)
        fun str(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun i32(v: Int) {
            out.write(v and 0xff); out.write((v shr 8) and 0xff)
            out.write((v shr 16) and 0xff); out.write((v shr 24) and 0xff)
        }
        fun i16(v: Int) {
            out.write(v and 0xff); out.write((v shr 8) and 0xff)
        }
        str("RIFF"); i32(36 + dataSize); str("WAVE")
        str("fmt "); i32(16); i16(1); i16(1)          // PCM, mono
        i32(sampleRate); i32(sampleRate * 2); i16(2); i16(16)
        str("data"); i32(dataSize)
        for (s in samples) {
            val v = (s.coerceIn(-1f, 1f) * 32767f).toInt()
            i16(v)
        }
        return out.toByteArray()
    }
}
