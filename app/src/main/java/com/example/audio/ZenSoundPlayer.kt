package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R
import java.util.concurrent.ConcurrentHashMap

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

internal class SoundPoolBackend(context: Context) : SoundBackend {

    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val sampleIds: Map<ZenSoundEffect, Int>

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSampleIds.add(sampleId)
            }
        }
        sampleIds = mapOf(
            ZenSoundEffect.KEY_TAP to soundPool.load(context, R.raw.sfx_key_tap, 1),
            ZenSoundEffect.CORRECT to soundPool.load(context, R.raw.sfx_correct, 1),
            ZenSoundEffect.INCORRECT to soundPool.load(context, R.raw.sfx_incorrect, 1),
            ZenSoundEffect.TIMEOUT to soundPool.load(context, R.raw.sfx_timeout, 1),
            ZenSoundEffect.SESSION_COMPLETE to soundPool.load(context, R.raw.sfx_session_complete, 1)
        )
    }

    override fun isLoaded(effect: ZenSoundEffect): Boolean {
        val sampleId = sampleIds[effect] ?: return false
        return sampleId != 0 && loadedSampleIds.contains(sampleId)
    }

    override fun playSound(effect: ZenSoundEffect, volume: Float) {
        val sampleId = sampleIds[effect] ?: return
        if (sampleId != 0) {
            soundPool.play(sampleId, volume, volume, 1, 0, 1.0f)
        }
    }

    override fun release() {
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

    @Volatile
    private var released = false

    fun play(effect: ZenSoundEffect, enabled: Boolean = true): Boolean {
        return ZenSoundDispatcher.dispatch(effect, enabled, released, backend)
    }

    fun release() {
        synchronized(this) {
            if (released) return
            released = true
        }
        try {
            backend.release()
        } catch (_: Throwable) {
            // Ignore release errors on teardown.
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
