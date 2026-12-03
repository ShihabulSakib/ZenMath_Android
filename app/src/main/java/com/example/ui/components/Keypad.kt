package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ZenTheme

internal data class KeypadDimensions(
    val keyWidth: Dp,
    val keyHeight: Dp,
    val enterHeight: Dp
)

internal fun calculateKeypadDimensions(
    totalWidth: Dp,
    screenHeight: Dp,
    horizontalPadding: Dp = 12.dp,
    gap: Dp = 8.dp
): KeypadDimensions {
    val availableWidth = (totalWidth - horizontalPadding * 2 - gap * 3).coerceAtLeast(0.dp)
    val keyWidth = (availableWidth / 4).coerceAtLeast(44.dp)
    val maxByHeight = (screenHeight * 0.40f - 20.dp - gap * 3) / 4
    val keyHeight = keyWidth
        .coerceAtMost(maxByHeight)
        .coerceAtLeast(44.dp)
    val enterHeight = keyHeight * 2 + gap
    return KeypadDimensions(
        keyWidth = keyWidth,
        keyHeight = keyHeight,
        enterHeight = enterHeight
    )
}

@Composable
fun Keypad(
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    negativeEnabled: Boolean = true,
    showFraction: Boolean = false,
    showDecimal: Boolean = true,
    showScientific: Boolean = false,
    isExponentActive: Boolean = false,
    hapticFeedbackEnabled: Boolean = true,
    onKeyPressSound: (() -> Unit)? = null
) {
    val colors = ZenTheme.colors
    val keypadHaptics = rememberKeypadHaptics()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.keypadBg)
            .testTag("keypad_container")
    ) {
        val horizontalPadding = 12.dp
        val gap = 8.dp
        // 4 keys across: fill available width evenly so keys span edge-to-edge without right-side dead space,
        // while capping key height by screen height so the keypad never crowds out the question.
        val screenH = LocalConfiguration.current.screenHeightDp.dp
        val dimensions = calculateKeypadDimensions(
            totalWidth = maxWidth,
            screenHeight = screenH,
            horizontalPadding = horizontalPadding,
            gap = gap
        )
        val keyWidth = dimensions.keyWidth
        val keyHeight = dimensions.keyHeight
        val enterHeight = dimensions.enterHeight

        Column(modifier = Modifier.fillMaxWidth()) {
            // Divider line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.keypadBorder)
            )

            // 4-row keypad grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                // Row 1: 1, 2, 3, backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    KeyButton(text = "1", onClick = { onKey("1") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(text = "2", onClick = { onKey("2") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(text = "3", onClick = { onKey("3") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = colors.keypadText.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        onClick = { onKey("backspace") },
                        width = keyWidth,
                        height = keyHeight,
                        disabled = disabled,
                        hapticEnabled = hapticFeedbackEnabled,
                        haptics = keypadHaptics,
                        onKeyPressSound = onKeyPressSound
                    )
                }

                // Row 2: 4, 5, 6, -
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    KeyButton(text = "4", onClick = { onKey("4") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(text = "5", onClick = { onKey("5") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(text = "6", onClick = { onKey("6") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                    KeyButton(
                        text = "−",
                        onClick = { onKey("-") },
                        width = keyWidth,
                        height = keyHeight,
                        disabled = disabled || (!negativeEnabled && !isExponentActive),
                        enabledAlpha = if (negativeEnabled || isExponentActive) 1f else 0.25f,
                        hapticEnabled = hapticFeedbackEnabled,
                        haptics = keypadHaptics,
                        onKeyPressSound = onKeyPressSound,
                        modifier = Modifier.testTag("key_minus")
                    )
                }

                // Rows 3 & 4: Left 3 cols (7, 8, 9 / ., 0, / or ×10^n) + Right col Enter button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    // Left 3 columns
                    Column(
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        // Row 3: 7, 8, 9
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            KeyButton(text = "7", onClick = { onKey("7") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                            KeyButton(text = "8", onClick = { onKey("8") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                            KeyButton(text = "9", onClick = { onKey("9") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)
                        }

                        // Row 4: . (or dimmed), 0, / or ×10^n
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            KeyButton(
                                text = ".",
                                onClick = { onKey(".") },
                                width = keyWidth,
                                height = keyHeight,
                                disabled = disabled || !showDecimal || isExponentActive,
                                enabledAlpha = if (showDecimal && !isExponentActive) 1f else 0.25f,
                                hapticEnabled = hapticFeedbackEnabled,
                                haptics = keypadHaptics,
                                onKeyPressSound = onKeyPressSound,
                                modifier = Modifier.testTag("key_decimal")
                            )

                            KeyButton(text = "0", onClick = { onKey("0") }, width = keyWidth, height = keyHeight, disabled = disabled, hapticEnabled = hapticFeedbackEnabled, haptics = keypadHaptics, onKeyPressSound = onKeyPressSound)

                            if (showFraction) {
                                KeyButton(
                                    text = "/",
                                    onClick = { onKey("/") },
                                    width = keyWidth,
                                    height = keyHeight,
                                    disabled = disabled,
                                    hapticEnabled = hapticFeedbackEnabled,
                                    haptics = keypadHaptics,
                                    onKeyPressSound = onKeyPressSound,
                                    modifier = Modifier.testTag("key_fraction")
                                )
                            } else {
                                val sciLabel = remember { RichTextHelper.formatMathText("×10^{n}") }
                                KeyButton(
                                    annotatedText = sciLabel,
                                    fontSize = 17.sp,
                                    onClick = { onKey("sci") },
                                    width = keyWidth,
                                    height = keyHeight,
                                    disabled = disabled || !showScientific,
                                    isHighlighted = isExponentActive,
                                    enabledAlpha = if (showScientific) 1f else 0.25f,
                                    hapticEnabled = hapticFeedbackEnabled,
                                    haptics = keypadHaptics,
                                    onKeyPressSound = onKeyPressSound,
                                    modifier = Modifier.testTag("key_sci")
                                )
                            }
                        }
                    }

                    // Right column: Enter button (spans rows 3 and 4)
                    KeyButton(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Submit Answer",
                                tint = colors.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        },
                        onClick = { onKey("enter") },
                        width = keyWidth,
                        height = enterHeight,
                        disabled = disabled,
                        isPrimary = true,
                        hapticEnabled = hapticFeedbackEnabled,
                        haptics = keypadHaptics,
                        onKeyPressSound = onKeyPressSound,
                        modifier = Modifier.testTag("key_enter")
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    width: Dp? = null,
    height: Dp? = null,
    text: String? = null,
    annotatedText: AnnotatedString? = null,
    fontSize: TextUnit = 24.sp,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    disabled: Boolean = false,
    isPrimary: Boolean = false,
    isHighlighted: Boolean = false,
    enabledAlpha: Float = 1f,
    hapticEnabled: Boolean = true,
    haptics: KeypadHaptics = rememberKeypadHaptics(),
    onKeyPressSound: (() -> Unit)? = null
) {
    val colors = ZenTheme.colors
    val shape = RoundedCornerShape(14.dp)

    val bgColor = when {
        isPrimary -> colors.primary
        isHighlighted -> colors.primary.copy(alpha = 0.22f)
        else -> colors.keypadBtn
    }
    val contentColor = if (isPrimary) colors.onPrimary else colors.keypadText

    val borderColor = when {
        isPrimary || isHighlighted -> colors.primary
        colors.isDark -> Color(0xFF52525B)
        else -> Color(0xFF000000)
    }

    val actualWidth = width ?: size
    val actualHeight = height ?: size
    val interaction = remember { MutableInteractionSource() }
    val isInteractive = !disabled && enabledAlpha > 0.3f

    Box(
        modifier = modifier
            .width(actualWidth)
            .height(actualHeight)
            .pressScale(interaction)
            .clip(shape)
            .background(bgColor.copy(alpha = if (disabled) 0.4f else enabledAlpha))
            .border(if (isHighlighted) 1.5.dp else 1.dp, borderColor, shape)
            .hapticClickable(
                enabled = isInteractive,
                hapticEnabled = hapticEnabled,
                haptics = haptics,
                interactionSource = interaction,
                indication = ripple(color = contentColor.copy(alpha = 0.2f)),
                onPressSound = onKeyPressSound,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            icon != null -> icon()
            annotatedText != null -> {
                Text(
                    text = annotatedText,
                    color = contentColor.copy(alpha = if (disabled) 0.4f else enabledAlpha),
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = RichTextHelper.MathFontFamily
                )
            }
            text != null -> {
                Text(
                    text = text,
                    color = contentColor.copy(alpha = if (disabled) 0.4f else enabledAlpha),
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
