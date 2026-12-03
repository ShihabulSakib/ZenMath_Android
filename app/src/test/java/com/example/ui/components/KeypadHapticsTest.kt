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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class FakeHapticBackend(
    override val sdkInt: Int = Build.VERSION_CODES.TIRAMISU,
    override val isViewHapticFeedbackEnabled: Boolean = true,
    override val isSystemTouchHapticsEnabled: Boolean = true,
    override val hasVibrator: Boolean = true,
    override val supportsPredefinedClick: Boolean = true,
    private val viewHapticResult: Boolean = true,
    private val throwOnViewHaptic: Boolean = false
) : HapticBackend {

    val viewHapticCalls = mutableListOf<Int>()
    val predefinedClickCalls = mutableListOf<VibratorUsage>()
    val oneShotCalls = mutableListOf<Pair<Long, VibratorUsage>>()
    val legacyCalls = mutableListOf<Long>()

    override fun performViewHaptic(constant: Int): Boolean {
        if (throwOnViewHaptic) {
            throw RuntimeException("Simulated view haptic failure")
        }
        viewHapticCalls.add(constant)
        return viewHapticResult
    }

    override fun vibratePredefinedClick(usage: VibratorUsage) {
        predefinedClickCalls.add(usage)
    }

    override fun vibrateOneShot(durationMs: Long, usage: VibratorUsage) {
        oneShotCalls.add(durationMs to usage)
    }

    override fun vibrateLegacy(durationMs: Long) {
        legacyCalls.add(durationMs)
    }
}

class KeypadHapticDispatcherTest {

    @Test
    fun `disabled haptic setting performs no view haptic and no vibration`() {
        val backend = FakeHapticBackend(sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

        KeypadHapticDispatcher.dispatchKeyPress(enabled = false, backend = backend)

        assertTrue(backend.viewHapticCalls.isEmpty())
        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `enabled with system touch haptics on API 34 uses KEYBOARD_PRESS and does not also vibrate`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            viewHapticResult = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_PRESS), backend.viewHapticCalls)
        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `enabled with system touch haptics on API 33 uses KEYBOARD_TAP and does not also vibrate`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            viewHapticResult = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), backend.viewHapticCalls)
        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `falls back to vibrator with USAGE_TOUCH and EFFECT_CLICK on API 33 when view haptic returns false and EFFECT_CLICK supported`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            supportsPredefinedClick = true,
            viewHapticResult = false
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), backend.viewHapticCalls)
        assertEquals(listOf(VibratorUsage.TOUCH), backend.predefinedClickCalls)
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `falls back to one-shot 18ms on API 33 when EFFECT_CLICK is unsupported`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            supportsPredefinedClick = false,
            viewHapticResult = false
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), backend.viewHapticCalls)
        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertEquals(
            listOf(KeypadHapticDispatcher.FALLBACK_DURATION_MS to VibratorUsage.TOUCH),
            backend.oneShotCalls
        )
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `skips muted view haptic and uses USAGE_HARDWARE_FEEDBACK when system touch haptics disabled on API 33+`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            isSystemTouchHapticsEnabled = false,
            supportsPredefinedClick = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertTrue(backend.viewHapticCalls.isEmpty())
        assertEquals(listOf(VibratorUsage.HARDWARE_FEEDBACK), backend.predefinedClickCalls)
        assertTrue(backend.oneShotCalls.isEmpty())
    }

    @Test
    fun `falls back to one-shot 18ms on API 26-29 when view haptic fails`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.Q,
            supportsPredefinedClick = true,
            viewHapticResult = false
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertEquals(
            listOf(KeypadHapticDispatcher.FALLBACK_DURATION_MS to VibratorUsage.TOUCH),
            backend.oneShotCalls
        )
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `falls back to legacy 18ms vibration on API 24-25 when view haptic fails`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.N,
            supportsPredefinedClick = false,
            viewHapticResult = false
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertTrue(backend.oneShotCalls.isEmpty())
        assertEquals(listOf(KeypadHapticDispatcher.FALLBACK_DURATION_MS), backend.legacyCalls)
    }

    @Test
    fun `does nothing safely when view haptic fails and device has no vibrator`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasVibrator = false,
            viewHapticResult = false
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP), backend.viewHapticCalls)
        assertTrue(backend.predefinedClickCalls.isEmpty())
        assertTrue(backend.oneShotCalls.isEmpty())
        assertTrue(backend.legacyCalls.isEmpty())
    }

    @Test
    fun `falls back to vibrator when view haptic throws exception`() {
        val backend = FakeHapticBackend(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            supportsPredefinedClick = true,
            throwOnViewHaptic = true
        )

        KeypadHapticDispatcher.dispatchKeyPress(enabled = true, backend = backend)

        assertEquals(listOf(VibratorUsage.TOUCH), backend.predefinedClickCalls)
    }
}

@RunWith(SafeRobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class KeypadHapticsRobolectricTest {

    @Test
    fun `reads system touch haptics setting without mutating view haptic flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context).apply { isHapticFeedbackEnabled = false }

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)

        val backend = AndroidHapticBackend(view, context)
        assertFalse(backend.isViewHapticFeedbackEnabled)
        assertFalse(backend.isSystemTouchHapticsEnabled)

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        assertTrue(backend.isSystemTouchHapticsEnabled)
        assertFalse(view.isHapticFeedbackEnabled)
    }

    @Test
    fun `vibrates with hardware feedback when system touch haptics disabled on SDK 36`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context).apply { isHapticFeedbackEnabled = false }
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        val shadowVibrator = shadowOf(vibratorManager.defaultVibrator)
        shadowVibrator.setHasVibrator(true)

        @Suppress("DEPRECATION")
        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)

        val haptics = KeypadHaptics(AndroidHapticBackend(view, context))
        haptics.performKeyPress(enabled = true)

        assertTrue(shadowVibrator.isVibrating)
        val attrs = shadowVibrator.vibrationAttributesFromLastVibration as? android.os.VibrationAttributes
        assertEquals(android.os.VibrationAttributes.USAGE_HARDWARE_FEEDBACK, attrs?.usage)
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
