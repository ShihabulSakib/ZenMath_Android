package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

enum class ZenSoundEffect(val volume: Float) {
    KEY_TAP(0.45f),
    CORRECT(0.75f),
    INCORRECT(0.65f),
    TIMEOUT(0.65f),
    SESSION_COMPLETE(0.80f)
}

internal interface SoundBackend {
    fun isLoaded(effect: ZenSoundEffect): Boolean
    fun playSound(effect: ZenSoundEffect, volume: Float)
    fun setGameplayActive(active: Boolean) {}
    fun release()
}

internal object ZenSoundDispatcher {
    fun dispatch(
        effect: ZenSoundEffect,
        enabled: Boolean,
        released: Boolean,
        backend: SoundBackend
    ): Boolean {
        if (!enabled || released || !backend.isLoaded(effect)) {
            return false
        }
        return try {
            backend.playSound(effect, effect.volume)
            true
        } catch (_: Throwable) {
            false
        }
    }
}

private fun resolveNativeOutputSampleRate(context: Context): Int {
    return try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull()
            ?.takeIf { it in 8000..192000 }
            ?: 48000
    } catch (_: Throwable) {
        48000
    }
}

private fun gameSonificationAttributes(): AudioAttributes {
    return AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
}

private fun buildStaticLowLatencyTrack(
    sampleRate: Int,
    bufferSizeBytes: Int,
    attributes: AudioAttributes
): AudioTrack? {
    val format = AudioFormat.Builder()
        .setSampleRate(sampleRate)
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
        .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                return track
            }
            track.release()
        } catch (_: Throwable) {
            // Fall through to PERFORMANCE_MODE_NONE.
        }
    }

    return try {
        val builder = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_NONE)
        }
        val track = builder.build()
        if (track.state == AudioTrack.STATE_INITIALIZED) {
            track
        } else {
            track.release()
            null
        }
    } catch (_: Throwable) {
        null
    }
}

/**
 * 4-voice pre-loaded static AudioTrack pool for zero-latency keypad tap playback.
 */
internal class StaticKeyTapPool(context: Context, nativeSampleRate: Int) {

    private class Voice(
        val track: AudioTrack,
        initialVolume: Float
    ) {
        private var hasPlayedOnce = false
        private var currentVolume = initialVolume
        private var released = false

        @Synchronized
        fun trigger(volume: Float): Boolean {
            if (released || track.state != AudioTrack.STATE_INITIALIZED) return false
            return try {
                if (hasPlayedOnce) {
                    if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                        track.stop()
                    }
                    track.reloadStaticData()
                    track.setPlaybackHeadPosition(0)
                }
                if (currentVolume != volume) {
                    track.setVolume(volume)
                    currentVolume = volume
                }
                hasPlayedOnce = true
                track.play()
                true
            } catch (_: Throwable) {
                false
            }
        }

        @Synchronized
        fun release() {
            if (released) return
            released = true
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private val voices: List<Voice>
    private val cursor = AtomicInteger(0)

    @Volatile
    private var released = false

    val isReady: Boolean
        get() = !released && voices.isNotEmpty()

    init {
        voices = createVoices(context, nativeSampleRate)
    }

    fun play(volume: Float): Boolean {
        if (released || voices.isEmpty()) return false
        val index = (cursor.getAndIncrement() and 0x7FFFFFFF) % voices.size
        return voices[index].trigger(volume)
    }

    fun release() {
        released = true
        voices.forEach { it.release() }
    }

    companion object {
        private const val VOICE_COUNT = 4

        private fun createVoices(context: Context, nativeSampleRate: Int): List<Voice> {
            val created = mutableListOf<Voice>()
            return try {
                val rawBytes = context.resources.openRawResource(R.raw.sfx_key_tap).use { it.readBytes() }
                val decoded = WavPcmDecoder.decodeMono16Bit(rawBytes) ?: return emptyList()
                val resampled = WavPcmDecoder.resampleLinear(decoded.samples, decoded.sampleRate, nativeSampleRate)
                val minBytes = AudioTrack.getMinBufferSize(
                    nativeSampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(0)
                val pcmShorts = WavPcmDecoder.padToMinBytes(resampled, minBytes)
                val pcmBytes = WavPcmDecoder.toLittleEndianBytes(pcmShorts)
                if (pcmBytes.isEmpty()) return emptyList()

                val attrs = gameSonificationAttributes()
                val initialVolume = ZenSoundEffect.KEY_TAP.volume
                for (i in 0 until VOICE_COUNT) {
                    val track = buildStaticLowLatencyTrack(nativeSampleRate, pcmBytes.size, attrs) ?: continue
                    val written = track.write(pcmBytes, 0, pcmBytes.size)
                    if (written > 0 && track.state == AudioTrack.STATE_INITIALIZED) {
                        track.setVolume(initialVolume)
                        created.add(Voice(track, initialVolume))
                    } else {
                        track.release()
                    }
                }
                created
            } catch (_: Throwable) {
                created.forEach { it.release() }
                emptyList()
            }
        }
    }
}

/**
 * Keeps the Android audio HAL out of power-save standby while gameplay is active on screen
 * so the first keypress after thinking for a few seconds has zero wakeup latency.
 */
internal class GameplayAudioKeepAlive(nativeSampleRate: Int) {

    private val track: AudioTrack?
    private val frameCount: Int

    @Volatile
    private var released = false

    init {
        val minBytes = AudioTrack.getMinBufferSize(
            nativeSampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(0)
        val targetFrames = (nativeSampleRate / 50).coerceAtLeast(256)
        val padded = WavPcmDecoder.padToMinBytes(ShortArray(targetFrames), minBytes)
        for (i in padded.indices) {
            padded[i] = if ((i and 1) == 0) 1 else -1
        }
        val pcmBytes = WavPcmDecoder.toLittleEndianBytes(padded)
        frameCount = padded.size
        val built = buildStaticLowLatencyTrack(
            sampleRate = nativeSampleRate,
            bufferSizeBytes = pcmBytes.size,
            attributes = gameSonificationAttributes()
        )
        if (built != null) {
            val written = built.write(pcmBytes, 0, pcmBytes.size)
            if (written > 0 && built.state == AudioTrack.STATE_INITIALIZED) {
                built.setVolume(0.01f)
                track = built
            } else {
                built.release()
                track = null
            }
        } else {
            track = null
        }
    }

    @Synchronized
    fun setActive(active: Boolean) {
        if (released) return
        val t = track ?: return
        if (t.state != AudioTrack.STATE_INITIALIZED) return
        try {
            if (active) {
                if (t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    t.setLoopPoints(0, frameCount, -1)
                    t.play()
                }
            } else {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.pause()
                    t.setPlaybackHeadPosition(0)
                }
            }
        } catch (_: Throwable) {
            // Ignore device-specific AudioTrack state errors.
        }
    }

    @Synchronized
    fun release() {
        if (released) return
        released = true
        val t = track ?: return
        try {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                t.stop()
            }
        } catch (_: Throwable) {
        }
        try {
            t.release()
        } catch (_: Throwable) {
        }
    }
}

internal class SoundPoolBackend(context: Context) : SoundBackend {

    private val nativeSampleRate = resolveNativeOutputSampleRate(context)
    private val keyTapPool = StaticKeyTapPool(context, nativeSampleRate)
    private val keepAlive = GameplayAudioKeepAlive(nativeSampleRate)
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(gameSonificationAttributes())
        .build()

    private val sampleIds: Map<ZenSoundEffect, Int>

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSampleIds.add(sampleId)
            }
        }
        sampleIds = buildMap {
            if (!keyTapPool.isReady) {
                put(ZenSoundEffect.KEY_TAP, soundPool.load(context, R.raw.sfx_key_tap, 1))
            }
            put(ZenSoundEffect.CORRECT, soundPool.load(context, R.raw.sfx_correct, 1))
            put(ZenSoundEffect.INCORRECT, soundPool.load(context, R.raw.sfx_incorrect, 1))
            put(ZenSoundEffect.TIMEOUT, soundPool.load(context, R.raw.sfx_timeout, 1))
            put(ZenSoundEffect.SESSION_COMPLETE, soundPool.load(context, R.raw.sfx_session_complete, 1))
        }
    }

    override fun isLoaded(effect: ZenSoundEffect): Boolean {
        if (effect == ZenSoundEffect.KEY_TAP && keyTapPool.isReady) {
            return true
        }
        val sampleId = sampleIds[effect] ?: return false
        return sampleId != 0 && loadedSampleIds.contains(sampleId)
    }

    override fun playSound(effect: ZenSoundEffect, volume: Float) {
        if (effect == ZenSoundEffect.KEY_TAP && keyTapPool.play(volume)) {
            return
        }
        val sampleId = sampleIds[effect] ?: return
        if (sampleId != 0) {
            soundPool.play(sampleId, volume, volume, 1, 0, 1.0f)
        }
    }

    override fun setGameplayActive(active: Boolean) {
        keepAlive.setActive(active)
    }

    override fun release() {
        keepAlive.release()
        keyTapPool.release()
        loadedSampleIds.clear()
        soundPool.release()
    }
}

private object NoOpSoundBackend : SoundBackend {
    override fun isLoaded(effect: ZenSoundEffect): Boolean = false
    override fun playSound(effect: ZenSoundEffect, volume: Float) = Unit
    override fun release() = Unit
}

/**
 * Low-latency built-in sound effect player for ZenMath.
 */
class ZenSoundPlayer internal constructor(
    private val backend: SoundBackend
) {
    constructor(context: Context) : this(createBackend(context))

    private val lifecycleLock = ReentrantReadWriteLock()

    @Volatile
    private var released = false

    fun play(effect: ZenSoundEffect, enabled: Boolean = true): Boolean {
        return lifecycleLock.read {
            ZenSoundDispatcher.dispatch(effect, enabled, released, backend)
        }
    }

    fun setGameplayActive(active: Boolean, soundEnabled: Boolean = true) {
        lifecycleLock.read {
            if (released) return
            val shouldWarm = active && soundEnabled
            try {
                backend.setGameplayActive(shouldWarm)
            } catch (_: Throwable) {
                // Ignore audio keep-alive errors.
            }
        }
    }

    fun release() {
        lifecycleLock.write {
            if (released) return
            released = true
            try {
                backend.setGameplayActive(false)
            } catch (_: Throwable) {
                // Ignore teardown errors.
            }
            try {
                backend.release()
            } catch (_: Throwable) {
                // Ignore release errors on teardown.
            }
        }
    }

    companion object {
        private fun createBackend(context: Context): SoundBackend {
            return try {
                SoundPoolBackend(context.applicationContext)
            } catch (_: Throwable) {
                NoOpSoundBackend
            }
        }
    }
}
