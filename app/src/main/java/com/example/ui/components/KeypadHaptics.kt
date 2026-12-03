package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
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

internal enum class VibratorUsage {
    TOUCH,
    HARDWARE_FEEDBACK
}

internal interface HapticBackend {
    val sdkInt: Int
    val isViewHapticFeedbackEnabled: Boolean
    val isSystemTouchHapticsEnabled: Boolean
    val hasVibrator: Boolean
    val supportsPredefinedClick: Boolean

    fun performViewHaptic(constant: Int): Boolean
    fun vibratePredefinedClick(usage: VibratorUsage)
    fun vibrateOneShot(durationMs: Long, usage: VibratorUsage)
    fun vibrateLegacy(durationMs: Long)
}

internal object KeypadHapticDispatcher {
    const val FALLBACK_DURATION_MS = 18L

    fun dispatchKeyPress(enabled: Boolean, backend: HapticBackend) {
        if (!enabled) return

        val viewConstant = if (backend.sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.KEYBOARD_PRESS
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }

        if (backend.isSystemTouchHapticsEnabled && backend.isViewHapticFeedbackEnabled) {
            val handled = try {
                backend.performViewHaptic(viewConstant)
            } catch (_: Throwable) {
                false
            }
            if (handled) return
        }

        if (!backend.hasVibrator) return

        val usage = if (backend.isSystemTouchHapticsEnabled) {
            VibratorUsage.TOUCH
        } else {
            VibratorUsage.HARDWARE_FEEDBACK
        }

        try {
            when {
                backend.sdkInt >= Build.VERSION_CODES.R && backend.supportsPredefinedClick -> {
                    backend.vibratePredefinedClick(usage)
                }
                backend.sdkInt >= Build.VERSION_CODES.O -> {
                    backend.vibrateOneShot(FALLBACK_DURATION_MS, usage)
                }
                else -> {
                    backend.vibrateLegacy(FALLBACK_DURATION_MS)
                }
            }
        } catch (_: Throwable) {
            // Ignore device-specific vibrator failures.
        }
    }
}

internal class AndroidHapticBackend(
    private val view: View,
    private val context: Context
) : HapticBackend {

    private val vibrator: Vibrator? = resolveVibrator(context)

    override val sdkInt: Int
        get() = Build.VERSION.SDK_INT

    override val isViewHapticFeedbackEnabled: Boolean
        get() = view.isHapticFeedbackEnabled

    override val isSystemTouchHapticsEnabled: Boolean
        get() = try {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
        } catch (_: Throwable) {
            true
        }

    override val hasVibrator: Boolean
        get() = try {
            vibrator?.hasVibrator() == true
        } catch (_: Throwable) {
            false
        }

    override val supportsPredefinedClick: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                vibrator?.areAllEffectsSupported(VibrationEffect.EFFECT_CLICK) ==
                    Vibrator.VIBRATION_EFFECT_SUPPORT_YES
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }

    override fun performViewHaptic(constant: Int): Boolean {
        return view.performHapticFeedback(constant)
    }

    override fun vibratePredefinedClick(usage: VibratorUsage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrateEffect(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK), usage)
        }
    }

    override fun vibrateOneShot(durationMs: Long, usage: VibratorUsage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrateEffect(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE),
                usage
            )
        }
    }

    override fun vibrateLegacy(durationMs: Long) {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(durationMs)
    }

    private fun vibrateEffect(effect: VibrationEffect, usage: VibratorUsage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrUsage = when (usage) {
                VibratorUsage.TOUCH -> VibrationAttributes.USAGE_TOUCH
                VibratorUsage.HARDWARE_FEEDBACK -> VibrationAttributes.USAGE_HARDWARE_FEEDBACK
            }
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(attrUsage))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttrs = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            vibrator?.vibrate(effect, audioAttrs)
        }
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
 * Triggers immediate finger-down haptic feedback on touch while avoiding double-firing on click
 * and still supporting accessibility/semantics click triggers.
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
                while (true) {
                    val initialEvent = awaitPointerEvent(PointerEventPass.Initial)
                    if (initialEvent.changes.any { it.changedToDownIgnoreConsumed() } &&
                        currentEnabled &&
                        !pressFeedbackFiredForPress.value
                    ) {
                        pressFeedbackFiredForPress.value = true
                        if (currentHapticEnabled) {
                            currentHaptics.performKeyPress(enabled = true)
                        }
                        currentOnPressSound?.invoke()
                    }
                    val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                    if (finalEvent.changes.none { it.pressed }) {
                        pressFeedbackFiredForPress.value = false
                    }
                }
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = enabled,
            onClick = {
                if (!pressFeedbackFiredForPress.value) {
                    if (currentHapticEnabled) {
                        currentHaptics.performKeyPress(enabled = true)
                    }
                    currentOnPressSound?.invoke()
                }
                pressFeedbackFiredForPress.value = false
                onClick()
            }
        )
}
