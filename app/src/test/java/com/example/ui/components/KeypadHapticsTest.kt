package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.example.SafeRobolectricTestRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class FakeHapticBackend(
    override val sdkInt: Int = Build.VERSION_CODES.TIRAMISU,
    override val hasVibrator: Boolean = true,
    private val viewHapticResult: Boolean = true,
    private val throwOnVibrator: Boolean = false,
    private val throwOnViewHaptic: Boolean = false
) : HapticBackend {

    val viewHapticCalls = mutableListOf<Int>()
    var predefinedClickCalls = 0
    val oneShotCalls = mutableListOf<Long>()
    val legacyCalls = mutableListOf<Long>()

    override fun vibratePredefinedClick() {
        if (throwOnVibrator) {
            throw RuntimeException("Simulated vibrator failure")
        }
        predefinedClickCalls++
    }

    override fun vibrateOneShot(durationMs: Long) {
        if (throwOnVibrator) {
            throw RuntimeException("Simulated vibrator failure")
        }
        oneShotCalls.add(durationMs)
    }

    override fun vibrateLegacy(durationMs: Long) {
        if (throwOnVibrator) {
            throw RuntimeException("Simulated vibrator failure")
        }
        legacyCalls.add(durationMs)
    }

    override fun performViewHaptic(constant: Int): Boolean {
        if (throwOnViewHaptic) {
            throw RuntimeException("Simulated view haptic failure")
        }
        viewHapticCalls.add(constant)
        return viewHapticResult
    }
}

class KeypadHapticDispatcherTest {

    @Test
    fun `disabled haptic setting performs no vibration and no view haptic`() {
        val backend = FakeHapticBackend(sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

        KeypadHapticDispatcher.dispatchKeyPress(enabled = false, backend = backend)

        assertEquals(0, backend.predefinedClickCalls)
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
        assertTrue(backend.viewHapticCalls.isEmpty())
    }

    @Test
    fun `enabled with vibrator on API 29-36 uses EFFECT_CLICK directly without calling view haptic`() {
        listOf(
            Build.VERSION_CODES.Q,
            Build.VERSION_CODES.TIRAMISU,
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            36
        ).forEach { sdk ->
            val backend = FakeHapticBackend(sdkInt = sdk, hasVibrator = true)

            KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

            assertEquals("Expected predefined click for SDK $sdk", 1, backend.predefinedClickCalls)
            assertTrue("Expected no oneShot calls for SDK $sdk", backend.oneShotCalls.isEmpty())
            assertTrue("Expected no legacy calls for SDK $sdk", backend.legacyCalls.isEmpty())
            assertTrue("Expected no view haptic calls for SDK $sdk", backend.viewHapticCalls.isEmpty())
        }
    }

    @Test
    fun `enabled with vibrator on API 26-28 uses 20ms one-shot directly without view haptic`() {
        listOf(Build.VERSION_CODES.O, Build.VERSION_CODES.P).forEach { sdk ->
            val backend = FakeHapticBackend(sdkInt = sdk, hasVibrator = true)

            KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

            assertEquals(0, backend.predefinedClickCalls)
            assertEquals(listOf(KeypadHapticDispatcher.FALLBACK_DURATION_MS), backend.oneShotCalls)
            assertTrue(backend.legacyCalls.isEmpty())
            assertTrue(backend.viewHapticCalls.isEmpty())
        }
    }

    @Test
    fun `enabled with vibrator on API 24-25 uses 20ms legacy vibration directly without view haptic`() {
        val backend = FakeHapticBackend(sdkInt = Build.VERSION_CODES.N, hasVibrator = true)

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(0, backend.predefinedClickCalls)
        assertTrue(backend.oneShotCalls.isEmpty())
        assertEquals(listOf(KeypadHapticDispatcher.FALLBACK_DURATION_MS), backend.legacyCalls)
        assertTrue(backend.viewHapticCalls.isEmpty())
    }

    @Test
    fun `falls back to view haptic when device has no vibrator`() {
        val api34Backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            hasVibrator = false
        )
        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = api34Backend)
        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_PRESS), api34Backend.viewHapticCalls)

        val api33Backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasVibrator = false
        )
        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = api33Backend)
        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), api33Backend.viewHapticCalls)
    }

    @Test
    fun `falls back to view haptic safely when vibrator throws exception`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasVibrator = true,
            throwOnVibrator = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(0, backend.predefinedClickCalls)
        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), backend.viewHapticCalls)
    }

    @Test
    fun `swallows exception when both vibrator and view haptic throw`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasVibrator = true,
            throwOnVibrator = true,
            throwOnViewHaptic = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(0, backend.predefinedClickCalls)
        assertTrue(backend.viewHapticCalls.isEmpty())
    }
}

@RunWith(SafeRobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class KeypadHapticsRobolectricTest {

    @Test
    fun `vibrates directly on SDK 36 whether system touch haptics is enabled or disabled without touch usage`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context).apply { isHapticFeedbackEnabled = false }
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        val shadowVibrator = shadowOf(vibratorManager.defaultVibrator)
        shadowVibrator.setHasVibrator(true)

        val haptics = KeypadHaptics(AndroidHapticBackend(view, context))

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        haptics.performKeyPress(enabled = true)
        assertTrue(shadowVibrator.isVibrating)
        val attrsWhenOn = shadowVibrator.vibrationAttributesFromLastVibration as? android.os.VibrationAttributes
        assertNotEquals(android.os.VibrationAttributes.USAGE_TOUCH, attrsWhenOn?.usage)
        assertNotEquals(android.os.VibrationAttributes.USAGE_HARDWARE_FEEDBACK, attrsWhenOn?.usage)

        vibratorManager.defaultVibrator.cancel()

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)
        haptics.performKeyPress(enabled = true)
        assertTrue(shadowVibrator.isVibrating)
        val attrsWhenOff = shadowVibrator.vibrationAttributesFromLastVibration as? android.os.VibrationAttributes
        assertNotEquals(android.os.VibrationAttributes.USAGE_TOUCH, attrsWhenOff?.usage)
        assertNotEquals(android.os.VibrationAttributes.USAGE_HARDWARE_FEEDBACK, attrsWhenOff?.usage)
        assertFalse(view.isHapticFeedbackEnabled)
    }

    @Test
    fun `disabled performKeyPress does not vibrate or mutate view`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context).apply { isHapticFeedbackEnabled = false }
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        val shadowVibrator = shadowOf(vibratorManager.defaultVibrator)
        shadowVibrator.setHasVibrator(true)

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)

        val haptics = KeypadHaptics(AndroidHapticBackend(view, context))
        haptics.performKeyPress(enabled = false)

        assertFalse(shadowVibrator.isVibrating)
        assertEquals(0L, shadowVibrator.milliseconds)
        assertNull(shadowVibrator.vibrationAttributesFromLastVibration)
        assertFalse(view.isHapticFeedbackEnabled)
    }
}
