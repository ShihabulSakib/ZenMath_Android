package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

internal interface HapticBackend {
    val sdkInt: Int
    val hasVibrator: Boolean

    fun vibratePredefinedClick()
    fun vibrateOneShot(durationMs: Long)
    fun vibrateLegacy(durationMs: Long)
    fun performViewHaptic(constant: Int): Boolean
}

internal object KeypadHapticDispatcher {
    const val FALLBACK_DURATION_MS = 20L

    fun dispatchKeyPress(enabled: Boolean, backend: HapticBackend) {
        if (!enabled) return

        if (backend.hasVibrator) {
            try {
                when {
                    backend.sdkInt >= Build.VERSION_CODES.Q -> {
                        backend.vibratePredefinedClick()
                        return
                    }
                    backend.sdkInt >= Build.VERSION_CODES.O -> {
                        backend.vibrateOneShot(FALLBACK_DURATION_MS)
                        return
                    }
                    else -> {
                        backend.vibrateLegacy(FALLBACK_DURATION_MS)
                        return
                    }
                }
            } catch (_: Throwable) {
                // Fall through to view haptic fallback.
            }
        }

        val viewConstant = if (backend.sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.KEYBOARD_PRESS
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        try {
            backend.performViewHaptic(viewConstant)
        } catch (_: Throwable) {
            // Ignore device-specific view haptic failures.
        }
    }
}

internal class AndroidHapticBackend(
    private val view: View,
    context: Context
) : HapticBackend {

    private val vibrator: Vibrator? = resolveVibrator(context)

    override val sdkInt: Int
        get() = Build.VERSION.SDK_INT

    override val hasVibrator: Boolean
        get() = try {
            vibrator?.hasVibrator() == true
        } catch (_: Throwable) {
            false
        }

    override fun vibratePredefinedClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        }
    }

    override fun vibrateOneShot(durationMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    override fun vibrateLegacy(durationMs: Long) {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(durationMs)
    }

    @Suppress("DEPRECATION")
    override fun performViewHaptic(constant: Int): Boolean {
        return view.performHapticFeedback(
            constant,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )
    }

    companion object {
        private fun resolveVibrator(context: Context): Vibrator? {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
}

/**
 * Coordinates single-pulse, immediate haptic feedback for keypad keys and MCQ options.
 */
class KeypadHaptics internal constructor(
    private val backend: HapticBackend
) {
    fun performKeyPress(enabled: Boolean = true) {
        KeypadHapticDispatcher.dispatchKeyPress(enabled, backend)
    }
}

@Composable
fun rememberKeypadHaptics(): KeypadHaptics {
    val view = LocalView.current
    val context = LocalContext.current
    return remember(view, context) {
        KeypadHaptics(AndroidHapticBackend(view, context))
    }
}

/**
 * Triggers immediate finger-down sound and haptic feedback on touch while avoiding double-firing
 * on click and still supporting accessibility/semantics click triggers.
 */
@Composable
fun Modifier.hapticClickable(
    enabled: Boolean,
    hapticEnabled: Boolean,
    haptics: KeypadHaptics,
    interactionSource: MutableInteractionSource,
    indication: Indication?,
    onPressSound: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentHapticEnabled by rememberUpdatedState(hapticEnabled)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentOnPressSound by rememberUpdatedState(onPressSound)
    val pressFeedbackFiredForPress = remember { mutableStateOf(false) }

    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                try {
                    while (true) {
                        val initialEvent = awaitPointerEvent(PointerEventPass.Initial)
                        val downCount = initialEvent.changes.count { it.changedToDownIgnoreConsumed() }
                        if (downCount > 0) {
                            if (initialEvent.changes.count { it.pressed } == downCount) {
                                pressFeedbackFiredForPress.value = false
                            }
                            if (currentEnabled && !pressFeedbackFiredForPress.value) {
                                pressFeedbackFiredForPress.value = true
                                currentOnPressSound?.invoke()
                                if (currentHapticEnabled) {
                                    currentHaptics.performKeyPress(enabled = true)
                                }
                            }
                        }
                        val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                        if (finalEvent.changes.none { it.pressed }) {
                            pressFeedbackFiredForPress.value = false
                        }
                    }
                } finally {
                    pressFeedbackFiredForPress.value = false
                }
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = enabled,
            onClick = {
                if (!pressFeedbackFiredForPress.value) {
                    currentOnPressSound?.invoke()
                    if (currentHapticEnabled) {
                        currentHaptics.performKeyPress(enabled = true)
                    }
                }
                pressFeedbackFiredForPress.value = false
                onClick()
            }
        )
}
