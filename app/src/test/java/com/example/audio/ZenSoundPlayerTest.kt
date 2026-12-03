package com.example.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.SafeRobolectricTestRunner
import com.example.data.PreferencesManager
import com.example.domain.GameSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class FakeSoundBackend(
    private val loadedEffects: Set<ZenSoundEffect> = ZenSoundEffect.entries.toSet(),
    private val throwOnPlay: Boolean = false
) : SoundBackend {

    val playedCalls = mutableListOf<Pair<ZenSoundEffect, Float>>()
    var releaseCount = 0

    override fun isLoaded(effect: ZenSoundEffect): Boolean = effect in loadedEffects

    override fun playSound(effect: ZenSoundEffect, volume: Float) {
        if (throwOnPlay) {
            throw IllegalStateException("Simulated playback failure")
        }
        playedCalls.add(effect to volume)
    }

    override fun release() {
        releaseCount++
    }
}

class ZenSoundPlayerUnitTest {

    @Test
    fun `GameSettings defaults soundEnabled to true`() {
        val settings = GameSettings()
        assertTrue(settings.soundEnabled)
    }

    @Test
    fun `plays loaded sound with effect volume when enabled`() {
        val backend = FakeSoundBackend()
        val player = ZenSoundPlayer(backend)

        val played = player.play(ZenSoundEffect.CORRECT, enabled = true)

        assertTrue(played)
        assertEquals(listOf(ZenSoundEffect.CORRECT to ZenSoundEffect.CORRECT.volume), backend.playedCalls)
    }

    @Test
    fun `does not play when disabled`() {
        val backend = FakeSoundBackend()
        val player = ZenSoundPlayer(backend)

        val played = player.play(ZenSoundEffect.KEY_TAP, enabled = false)

        assertFalse(played)
        assertTrue(backend.playedCalls.isEmpty())
    }

    @Test
    fun `does not play when sound is not yet loaded`() {
        val backend = FakeSoundBackend(loadedEffects = setOf(ZenSoundEffect.KEY_TAP))
        val player = ZenSoundPlayer(backend)

        val played = player.play(ZenSoundEffect.SESSION_COMPLETE, enabled = true)

        assertFalse(played)
        assertTrue(backend.playedCalls.isEmpty())
    }

    @Test
    fun `does not play after release and release is idempotent`() {
        val backend = FakeSoundBackend()
        val player = ZenSoundPlayer(backend)

        player.release()
        player.release()
        val played = player.play(ZenSoundEffect.CORRECT, enabled = true)

        assertFalse(played)
        assertEquals(1, backend.releaseCount)
        assertTrue(backend.playedCalls.isEmpty())
    }

    @Test
    fun `swallows backend playback exception safely`() {
        val backend = FakeSoundBackend(throwOnPlay = true)
        val player = ZenSoundPlayer(backend)

        val played = player.play(ZenSoundEffect.TIMEOUT, enabled = true)

        assertFalse(played)
    }

    @Test
    fun `all default sound effects have valid volume in range 0 to 1`() {
        ZenSoundEffect.entries.forEach { effect ->
            assertTrue("${effect.name} volume must be > 0", effect.volume > 0f)
            assertTrue("${effect.name} volume must be <= 1", effect.volume <= 1f)
        }
    }
}

@RunWith(SafeRobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class SoundPreferencesRobolectricTest {

    @Test
    fun `PreferencesManager defaults soundEnabled to true and persists toggle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
        prefs.clearAllPreferences()

        val defaultSettings = prefs.loadSettings()
        assertTrue(defaultSettings.soundEnabled)

        prefs.saveSettings(defaultSettings.copy(soundEnabled = false))
        assertFalse(PreferencesManager(context).loadSettings().soundEnabled)

        prefs.saveSettings(defaultSettings.copy(soundEnabled = true))
        assertTrue(PreferencesManager(context).loadSettings().soundEnabled)
    }
}
