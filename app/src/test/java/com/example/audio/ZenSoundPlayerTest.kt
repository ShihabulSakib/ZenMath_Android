package com.example.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.SafeRobolectricTestRunner
import com.example.data.PreferencesManager
import com.example.domain.GameSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class FakeSoundBackend(
    private val loadedEffects: Set<ZenSoundEffect> = ZenSoundEffect.entries.toSet(),
    private val throwOnPlay: Boolean = false,
    private val throwOnGameplayActive: Boolean = false
) : SoundBackend {

    val playedCalls = mutableListOf<Pair<ZenSoundEffect, Float>>()
    val gameplayActiveCalls = mutableListOf<Boolean>()
    var releaseCount = 0

    override fun isLoaded(effect: ZenSoundEffect): Boolean = effect in loadedEffects

    override fun playSound(effect: ZenSoundEffect, volume: Float) {
        if (throwOnPlay) {
            throw IllegalStateException("Simulated playback failure")
        }
        playedCalls.add(effect to volume)
    }

    override fun setGameplayActive(active: Boolean) {
        if (throwOnGameplayActive) {
            throw IllegalStateException("Simulated gameplay warm failure")
        }
        gameplayActiveCalls.add(active)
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

    @Test
    fun `setGameplayActive delegates true only when active and soundEnabled and false on release`() {
        val backend = FakeSoundBackend()
        val player = ZenSoundPlayer(backend)

        player.setGameplayActive(active = true, soundEnabled = false)
        player.setGameplayActive(active = true, soundEnabled = true)
        player.setGameplayActive(active = false, soundEnabled = true)
        player.release()
        player.setGameplayActive(active = true, soundEnabled = true)

        assertEquals(listOf(false, true, false, false), backend.gameplayActiveCalls)
    }

    @Test
    fun `setGameplayActive swallows backend exceptions safely`() {
        val backend = FakeSoundBackend(throwOnGameplayActive = true)
        val player = ZenSoundPlayer(backend)

        player.setGameplayActive(active = true, soundEnabled = true)
        player.release()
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

    @Test
    fun `ZenSoundPlayer plays KEY_TAP immediately at 48000 Hz and toggles gameplay active safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawBytes = context.resources.openRawResource(R.raw.sfx_key_tap).use { it.readBytes() }
        val decoded = WavPcmDecoder.decodeMono16Bit(rawBytes)
        assertNotNull(decoded)
        assertEquals(48000, decoded!!.sampleRate)

        val player = ZenSoundPlayer(context)
        try {
            player.setGameplayActive(active = true, soundEnabled = true)
            assertTrue(player.play(ZenSoundEffect.KEY_TAP, enabled = true))
            assertTrue(player.play(ZenSoundEffect.KEY_TAP, enabled = true))
            player.setGameplayActive(active = false, soundEnabled = true)
        } finally {
            player.release()
        }
    }
}
