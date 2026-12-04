package com.example.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

internal data class DecodedWav(
    val sampleRate: Int,
    val samples: ShortArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedWav) return false
        return sampleRate == other.sampleRate && samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int = 31 * sampleRate + samples.contentHashCode()
}

internal object WavPcmDecoder {

    private const val PCM_FORMAT_TAG = 1

    fun decodeMono16Bit(bytes: ByteArray): DecodedWav? {
        if (bytes.size < 44) return null
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        if (!matchesAscii(bytes, 0, "RIFF") || !matchesAscii(bytes, 8, "WAVE")) {
            return null
        }

        var fmtFound = false
        var audioFormat = -1
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkSize = buffer.getInt(offset + 4)
            if (chunkSize < 0) return null
            val payloadStart = offset + 8
            val available = (bytes.size - payloadStart).coerceAtLeast(0)
            val clampedSize = chunkSize.coerceAtMost(available)

            when {
                !fmtFound && matchesAscii(bytes, offset, "fmt ") && clampedSize >= 16 -> {
                    fmtFound = true
                    audioFormat = buffer.getShort(payloadStart).toInt() and 0xFFFF
                    channels = buffer.getShort(payloadStart + 2).toInt() and 0xFFFF
                    sampleRate = buffer.getInt(payloadStart + 4)
                    bitsPerSample = buffer.getShort(payloadStart + 14).toInt() and 0xFFFF
                }
                dataOffset < 0 && matchesAscii(bytes, offset, "data") -> {
                    dataOffset = payloadStart
                    dataSize = clampedSize
                }
            }

            if (fmtFound && dataOffset >= 0) break

            val paddedSize = chunkSize.toLong() + (chunkSize and 1).toLong()
            val nextOffsetLong = payloadStart.toLong() + paddedSize
            if (nextOffsetLong <= offset.toLong() || nextOffsetLong > bytes.size.toLong()) break
            offset = nextOffsetLong.toInt()
        }

        if (!fmtFound ||
            audioFormat != PCM_FORMAT_TAG ||
            channels <= 0 ||
            sampleRate <= 0 ||
            bitsPerSample != 16 ||
            dataOffset < 0 ||
            dataSize < channels * 2
        ) {
            return null
        }

        val bytesPerFrame = channels * 2
        val frameCount = dataSize / bytesPerFrame
        val mono = ShortArray(frameCount)
        var readPos = dataOffset
        if (channels == 1) {
            for (i in 0 until frameCount) {
                mono[i] = buffer.getShort(readPos)
                readPos += 2
            }
        } else {
            for (i in 0 until frameCount) {
                var sum = 0
                for (ch in 0 until channels) {
                    sum += buffer.getShort(readPos).toInt()
                    readPos += 2
                }
                mono[i] = (sum / channels).toShort()
            }
        }
        return DecodedWav(sampleRate = sampleRate, samples = mono)
    }

    fun resampleLinear(samples: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (samples.isEmpty() || fromRate <= 0 || toRate <= 0 || fromRate == toRate) {
            return samples
        }
        val outCount = ((samples.size.toDouble() * toRate.toDouble()) / fromRate.toDouble())
            .roundToInt()
            .coerceAtLeast(1)
        val out = ShortArray(outCount)
        val step = fromRate.toDouble() / toRate.toDouble()
        for (i in 0 until outCount) {
            val pos = i * step
            val idx0 = pos.toInt().coerceIn(0, samples.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(samples.lastIndex)
            val frac = pos - idx0
            val interpolated = samples[idx0] + (samples[idx1] - samples[idx0]) * frac
            out[i] = interpolated.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun padToMinBytes(samples: ShortArray, minBufferBytes: Int): ShortArray {
        if (minBufferBytes <= 0) return samples
        val minShorts = (minBufferBytes + 1) / 2
        if (samples.size >= minShorts) return samples
        return samples.copyOf(minShorts)
    }

    fun toLittleEndianBytes(samples: ShortArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = samples[i].toInt()
            val byteIdx = i * 2
            bytes[byteIdx] = (v and 0xFF).toByte()
            bytes[byteIdx + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        return bytes
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, tag: String): Boolean {
        if (offset + tag.length > bytes.size) return false
        for (i in tag.indices) {
            if (bytes[offset + i] != tag[i].code.toByte()) return false
        }
        return true
    }
}
