package com.example.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavPcmDecoderTest {

    private fun buildPcmWav(
        sampleRate: Int,
        channels: Int,
        samples: ShortArray,
        extraJunkChunk: Boolean = false
    ): ByteArray {
        val dataBytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
            samples.forEach { putShort(it) }
        }.array()

        val fmtPayload = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * 2)
            putShort((channels * 2).toShort())
            putShort(16) // bits per sample
        }.array()

        val body = ByteArrayOutputStream().apply {
            write("WAVE".toByteArray(Charsets.US_ASCII))
            write("fmt ".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(fmtPayload.size).array())
            write(fmtPayload)
            if (extraJunkChunk) {
                write("JUNK".toByteArray(Charsets.US_ASCII))
                write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(4).array())
                write(byteArrayOf(1, 2, 3, 4))
            }
            write("data".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(dataBytes.size).array())
            write(dataBytes)
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(body.size).array())
            write(body)
        }.toByteArray()
    }

    @Test
    fun `decodeMono16Bit parses sample rate and samples including non-zero leading transient`() {
        val expected = shortArrayOf(120, -450, 9000, -32000, 15)
        val wav = buildPcmWav(sampleRate = 48000, channels = 1, samples = expected, extraJunkChunk = true)

        val decoded = WavPcmDecoder.decodeMono16Bit(wav)

        assertNotNull(decoded)
        assertEquals(48000, decoded!!.sampleRate)
        assertArrayEquals(expected, decoded.samples)
    }

    @Test
    fun `decodeMono16Bit downmixes stereo to mono`() {
        val stereoSamples = shortArrayOf(1000, 3000, -2000, -4000)
        val wav = buildPcmWav(sampleRate = 48000, channels = 2, samples = stereoSamples)

        val decoded = WavPcmDecoder.decodeMono16Bit(wav)

        assertNotNull(decoded)
        assertEquals(48000, decoded!!.sampleRate)
        assertArrayEquals(shortArrayOf(2000, -3000), decoded.samples)
    }

    @Test
    fun `decodeMono16Bit handles data chunk before fmt chunk`() {
        val expected = shortArrayOf(42, -99, 1234)
        val dataBytes = ByteBuffer.allocate(expected.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
            expected.forEach { putShort(it) }
        }.array()
        val fmtPayload = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(1)
            putShort(1)
            putInt(48000)
            putInt(48000 * 2)
            putShort(2)
            putShort(16)
        }.array()
        val body = ByteArrayOutputStream().apply {
            write("WAVE".toByteArray(Charsets.US_ASCII))
            write("data".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(dataBytes.size).array())
            write(dataBytes)
            write("fmt ".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(fmtPayload.size).array())
            write(fmtPayload)
        }.toByteArray()
        val wav = ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(body.size).array())
            write(body)
        }.toByteArray()

        val decoded = WavPcmDecoder.decodeMono16Bit(wav)

        assertNotNull(decoded)
        assertEquals(48000, decoded!!.sampleRate)
        assertArrayEquals(expected, decoded.samples)
    }

    @Test
    fun `decodeMono16Bit returns null for invalid header`() {
        assertNull(WavPcmDecoder.decodeMono16Bit("NOT_A_WAV".toByteArray()))
    }

    @Test
    fun `toLittleEndianBytes encodes signed 16-bit samples in little endian order`() {
        val bytes = WavPcmDecoder.toLittleEndianBytes(shortArrayOf(0x0102, -1))
        assertArrayEquals(byteArrayOf(0x02, 0x01, -1, -1), bytes)
    }

    @Test
    fun `resampleLinear returns same instance when rates match`() {
        val samples = shortArrayOf(10, 20, 30, 40)
        val resampled = WavPcmDecoder.resampleLinear(samples, 48000, 48000)

        assertSame(samples, resampled)
    }

    @Test
    fun `resampleLinear scales frame count proportionally across sample rates`() {
        val samples = ShortArray(480) { it.toShort() }
        val down = WavPcmDecoder.resampleLinear(samples, 48000, 44100)
        val up = WavPcmDecoder.resampleLinear(samples, 48000, 96000)

        assertEquals(441, down.size)
        assertEquals(960, up.size)
        assertEquals(samples.first(), down.first())
        assertEquals(samples.first(), up.first())
    }

    @Test
    fun `padToMinBytes appends trailing zeros while keeping leading waveform untouched`() {
        val samples = shortArrayOf(9297, -5000, 1200)
        val padded = WavPcmDecoder.padToMinBytes(samples, minBufferBytes = 16)

        assertEquals(8, padded.size)
        assertEquals(9297.toShort(), padded[0])
        assertEquals((-5000).toShort(), padded[1])
        assertEquals(1200.toShort(), padded[2])
        for (i in 3 until padded.size) {
            assertTrue("Expected zero padding at index $i", padded[i] == 0.toShort())
        }
    }
}
