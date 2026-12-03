package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloat
import com.example.ui.components.mathGrid
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ConstantEntry
import com.example.data.ConstantsData
import com.example.data.ConstantsLoader
import com.example.data.MathConstantEntry
import com.example.domain.GameMode
import com.example.domain.MathProblem
import com.example.domain.ScientificInputParser
import com.example.ui.FeedbackType
import com.example.ui.components.Keypad
import com.example.ui.components.RichTextHelper
import com.example.ui.components.ZenProgressBar
import com.example.ui.components.hapticClickable
import com.example.ui.components.pressScale
import com.example.ui.components.rememberKeypadHaptics
import com.example.ui.theme.ZenTheme

@Composable
fun GameScreen(
    currentQuestion: Int,
    totalQuestions: Int,
    timeRemaining: Int,
    currentQuestionElapsedMs: Long,
    problem: MathProblem?,
    userInput: String,
    feedback: FeedbackType,
    mode: GameMode,
    streak: Int,
    showStreak: Boolean,
    allowNegativeResults: Boolean,
    onKey: (String) -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
    hapticFeedbackEnabled: Boolean = true,
    onKeyPressSound: () -> Unit = {},
    onSelectMcqOption: (String) -> Unit = {},
    hintRevealed: Boolean = false,
    onRevealHint: () -> Unit = {},
    waitingForManualNext: Boolean = false,
    onManualNext: () -> Unit = {}
) {
    val colors = ZenTheme.colors

    val elapsedSec = currentQuestionElapsedMs / 1000f
    val stopwatchStr = String.format(java.util.Locale.US, "%.1fs", elapsedSec)
    val isTimeLow = timeRemaining in 1..5

    val negativeEnabled = (mode == GameMode.SUBTRACTION && allowNegativeResults) ||
            (mode == GameMode.MIXED && allowNegativeResults) ||
            mode in listOf(
                GameMode.CHAIN_CALCULATION,
                GameMode.APPROXIMATION,
                GameMode.NUMBER_SERIES,
                GameMode.SCIENTIFIC_NOTATION,
                GameMode.COMPOSITE_LOGS_ROOTS,
                GameMode.CONSTANTS,
                GameMode.SPEED_ROUND,
                GameMode.WEAK_SPOTS,
                GameMode.MISTAKE_REVIEW
            )
    val showFraction = mode == GameMode.FRACTION ||
            mode == GameMode.MATH_CONSTANTS ||
            problem?.topicTag?.startsWith("math-constant-") == true ||
            (problem?.answerSpec as? com.example.domain.AnswerSpec.FractionSpec)?.isFractionToDecimal == false
    val showDecimal = mode in listOf(
        GameMode.FRACTION,
        GameMode.MULTIPLICATION,
        GameMode.DIVISION,
        GameMode.MIXED,
        GameMode.PERCENTAGE,
        GameMode.SQUARE,
        GameMode.APPROXIMATION,
        GameMode.MEMORY_TABLES,
        GameMode.SCIENTIFIC_NOTATION,
        GameMode.PH_POH,
        GameMode.COMPOSITE_LOGS_ROOTS,
        GameMode.CONSTANTS,
        GameMode.ATOMIC_MASSES,
        GameMode.UNIT_CONVERSIONS,
        GameMode.MATH_CONSTANTS,
        GameMode.SPEED_ROUND,
        GameMode.WEAK_SPOTS,
        GameMode.MISTAKE_REVIEW
    ) || problem?.topicTag == "sqrt-irrational" || problem?.topicTag == "multiplication-decimal" || problem?.answer?.contains(".") == true
    val showScientific = mode in listOf(
        GameMode.APPROXIMATION,
        GameMode.SCIENTIFIC_NOTATION,
        GameMode.PH_POH,
        GameMode.COMPOSITE_LOGS_ROOTS,
        GameMode.CONSTANTS,
        GameMode.UNIT_CONVERSIONS,
        GameMode.SPEED_ROUND,
        GameMode.WEAK_SPOTS,
        GameMode.MISTAKE_REVIEW
    ) || problem?.answerSpec is com.example.domain.AnswerSpec.ScientificValue
    val isExponentActive = userInput.contains(ScientificInputParser.SCI_MARKER)

    // Flash background on feedback
    val feedbackBgColor by animateColorAsState(
        targetValue = when (feedback) {
            FeedbackType.CORRECT -> colors.correct.copy(alpha = 0.08f)
            FeedbackType.INCORRECT -> colors.incorrect.copy(alpha = 0.08f)
            FeedbackType.TIMEOUT -> colors.timeout.copy(alpha = 0.08f)
            FeedbackType.NONE -> colors.surface
        },
        label = "feedback_bg"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(feedbackBgColor)
            .testTag("game_screen")
    ) {
        // Upper Game Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // Header: Progress bar + Centered Timer Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Full width progress bar (hidden in open-ended Speed Round)
                if (mode != GameMode.SPEED_ROUND) {
                    ZenProgressBar(
                        value = currentQuestion,
                        max = totalQuestions,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Subheader: Q counter (Left), Centered Timer (Center), Stats & Quit (Right)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    // Left: Q counter + Hint button
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (mode == GameMode.SPEED_ROUND) "Q $currentQuestion" else "Q $currentQuestion/$totalQuestions",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = colors.textSecondary.copy(alpha = 0.7f),
                            letterSpacing = 1.sp
                        )

                        if (problem?.solutionSteps?.isNotEmpty() == true && feedback == FeedbackType.NONE && mode != GameMode.SPEED_ROUND) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (hintRevealed) colors.primary.copy(alpha = 0.18f) else colors.card)
                                    .border(1.dp, if (hintRevealed) colors.primary else colors.cardBorder, RoundedCornerShape(8.dp))
                                    .clickable { onRevealHint() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("hint_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lightbulb,
                                    contentDescription = "Hint",
                                    tint = colors.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Hint",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary
                                )
                            }
                        }
                    }

                    // CENTER: Stopwatch or Speed Round Countdown
                    val centerTimerText = if (mode == GameMode.SPEED_ROUND) {
                        val m = timeRemaining / 60
                        val s = timeRemaining % 60
                        String.format(java.util.Locale.US, "%d:%02d", m, s)
                    } else {
                        stopwatchStr
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isTimeLow) colors.incorrect.copy(alpha = 0.12f) else colors.card)
                            .border(
                                1.dp,
                                if (isTimeLow) colors.incorrect.copy(alpha = 0.5f) else colors.cardBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Timer",
                                tint = if (isTimeLow) colors.incorrect else colors.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = centerTimerText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (isTimeLow) colors.incorrect else colors.textMain
                            )
                        }
                    }

                    // Right: Streak and Quit (Stopwatch is centered at top)
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showStreak && streak > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = colors.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = streak.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = colors.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onQuit() }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Quit",
                                tint = colors.textSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Quit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            // Central Question Display
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.card.copy(alpha = 0.55f))
                    .mathGrid(colors.cardBorder)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Subject chip for Constants drill (Section 5.4: always show subject chip, full name, and symbol together)
                    problem?.subjectLabel?.let { subj ->
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("subject_chip")
                        ) {
                            Text(
                                text = subj.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = colors.primary
                            )
                        }
                    }

                    problem?.constantSymbol?.let { sym ->
                        Text(
                            text = RichTextHelper.formatSymbol(sym),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = RichTextHelper.MathFontFamily,
                            color = colors.primary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    val questionText = problem?.questionDisplay ?: ""
                    val textSize = when {
                        problem?.constantSymbol != null -> 22.sp
                        mode in listOf(GameMode.RATIO, GameMode.CHAIN_CALCULATION, GameMode.NUMBER_SERIES, GameMode.PH_POH) -> 26.sp
                        questionText.length > 24 -> 24.sp
                        questionText.length > 10 -> 32.sp
                        else -> 52.sp
                    }

                    Text(
                        text = RichTextHelper.formatMathText(questionText),
                        fontSize = textSize,
                        fontWeight = FontWeight.Bold,
                        fontFamily = RichTextHelper.MathFontFamily,
                        textAlign = TextAlign.Center,
                        color = colors.textMain,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("question_text")
                    )

                    if (mode == GameMode.CONSTANTS && !problem?.unitText.isNullOrEmpty()) {
                        Text(
                            text = "[${RichTextHelper.formatMathText(problem?.unitText ?: "")}]",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = RichTextHelper.MathFontFamily,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("constant_target_unit")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Answer / Feedback Display
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val unitSuffix = problem?.unitText?.let { " $it" } ?: ""
                        when (feedback) {
                            FeedbackType.NONE -> {
                                if (userInput.isNotEmpty()) {
                                    Text(
                                        text = RichTextHelper.formatInputDisplay(userInput),
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = RichTextHelper.MathFontFamily,
                                        color = colors.primary,
                                        modifier = Modifier.testTag("user_input_display")
                                    )
                                } else {
                                    // Empty answer slot with blinking caret (notebook-style)
                                    val blink = rememberInfiniteTransition(label = "caret")
                                    val caretAlpha by blink.animateFloat(
                                        initialValue = 0.15f,
                                        targetValue = 0.9f,
                                        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
                                        label = "caret_alpha"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(48.dp)
                                            .drawBehind {
                                                drawLine(
                                                    colors.primary.copy(alpha = 0.5f),
                                                    androidx.compose.ui.geometry.Offset(0f, size.height),
                                                    androidx.compose.ui.geometry.Offset(size.width, size.height),
                                                    4f
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(30.dp)
                                                .background(colors.primary.copy(alpha = caretAlpha))
                                        )
                                    }
                                }
                            }
                            FeedbackType.CORRECT -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Correct",
                                            tint = colors.correct,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            text = "Correct!",
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = colors.correct
                                        )
                                    }
                                    if (unitSuffix.isNotEmpty()) {
                                        Text(
                                            text = RichTextHelper.formatMathText("${problem?.answer ?: ""}$unitSuffix"),
                                            fontSize = 13.sp,
                                            fontFamily = RichTextHelper.MathFontFamily,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                            FeedbackType.TIMEOUT -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TimerOff,
                                            contentDescription = "Timeout",
                                            tint = colors.timeout,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = "Time's Up",
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = colors.timeout
                                        )
                                    }
                                    Text(
                                        text = RichTextHelper.formatMathText("Answer: ${problem?.answer ?: ""}$unitSuffix"),
                                        fontSize = 14.sp,
                                        fontFamily = RichTextHelper.MathFontFamily,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            FeedbackType.INCORRECT -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cancel,
                                            contentDescription = "Incorrect",
                                            tint = colors.incorrect,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = RichTextHelper.formatInputDisplay(userInput),
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = RichTextHelper.MathFontFamily,
                                            color = colors.incorrect
                                        )
                                    }
                                    Text(
                                        text = RichTextHelper.formatMathText("Answer: ${problem?.answer ?: ""}$unitSuffix"),
                                        fontSize = 14.sp,
                                        fontFamily = RichTextHelper.MathFontFamily,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (waitingForManualNext) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onManualNext,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(46.dp)
                                .testTag("next_question_btn")
                        ) {
                            Text(
                                text = "Next Question",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Next",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Solution Steps Card (shown when Hint tapped OR on answer feedback)
                    val steps = problem?.solutionSteps.orEmpty()
                    val showStepsCard = steps.isNotEmpty() && (hintRevealed || feedback != FeedbackType.NONE)
                    if (showStepsCard) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val cardShape = RoundedCornerShape(16.dp)
                        val dataset = remember { ConstantsLoader.getDataset(failLoudly = false) }
                        val confusableNotes = remember(problem?.confusableIds) {
                            val allEntities = dataset.constants.associateBy { it.id } +
                                    dataset.referenceValues.associateBy { it.id } +
                                    dataset.mathConstants.associateBy { it.id }
                            problem?.confusableIds.orEmpty().mapNotNull { cid ->
                                allEntities[cid]
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(colors.card)
                                .border(1.dp, colors.cardBorder, cardShape)
                                .padding(14.dp)
                                .testTag("solution_steps_card")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = when {
                                        mode == GameMode.CONSTANTS -> "CONSTANT DETAILS & MEMORY AID"
                                        feedback == FeedbackType.NONE -> "HINT / STEPS"
                                        else -> "SOLUTION STEPS"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                    color = colors.primary
                                )
                                steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = RichTextHelper.formatMathText("${idx + 1}. $step"),
                                        fontSize = 12.sp,
                                        fontFamily = RichTextHelper.MathFontFamily,
                                        color = colors.textMain
                                    )
                                }
                                if (confusableNotes.isNotEmpty() && feedback != FeedbackType.NONE) {
                                    val cText = confusableNotes.joinToString("; ") { c ->
                                        when (c) {
                                            is ConstantEntry -> "${c.name} (${c.symbol.shortSymbol})"
                                            is MathConstantEntry -> "${c.name} (${c.symbol.shortSymbol})"
                                            else -> ""
                                        }
                                    }
                                    Text(
                                        text = "Do not confuse with: $cText",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFF59E0B),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Area: 2×2 Multiple Choice Grid OR Numeric/Scientific Keypad
        val mcqOptions = problem?.mcqOptions
        if (mcqOptions != null && mcqOptions.size >= 4) {
            val mcqHaptics = rememberKeypadHaptics()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("mcq_grid"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val optIdx = rowIdx * 2 + colIdx
                            val option = mcqOptions[optIdx]
                            val isSelected = userInput == option
                            val isCorrectOpt = option == problem.answer
                            val shape = RoundedCornerShape(18.dp)
                            val interaction = remember { MutableInteractionSource() }

                            val cardBg = when {
                                feedback != FeedbackType.NONE && isCorrectOpt -> colors.correct.copy(alpha = 0.2f)
                                feedback == FeedbackType.INCORRECT && isSelected -> colors.incorrect.copy(alpha = 0.2f)
                                isSelected -> colors.primary.copy(alpha = 0.15f)
                                else -> colors.card
                            }
                            val borderColor = when {
                                feedback != FeedbackType.NONE && isCorrectOpt -> colors.correct
                                feedback == FeedbackType.INCORRECT && isSelected -> colors.incorrect
                                isSelected -> colors.primary
                                else -> colors.cardBorder
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(74.dp)
                                    .pressScale(interaction)
                                    .clip(shape)
                                    .background(cardBg)
                                    .border(1.5.dp, borderColor, shape)
                                    .hapticClickable(
                                        enabled = feedback == FeedbackType.NONE,
                                        hapticEnabled = hapticFeedbackEnabled,
                                        haptics = mcqHaptics,
                                        interactionSource = interaction,
                                        indication = ripple(color = colors.primary.copy(alpha = 0.2f)),
                                        onPressSound = onKeyPressSound,
                                        onClick = { onSelectMcqOption(option) }
                                    )
                                    .padding(horizontal = 10.dp)
                                    .testTag("mcq_option_$optIdx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = RichTextHelper.formatMathText(option),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = RichTextHelper.MathFontFamily,
                                    color = colors.textMain,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Keypad(
                onKey = onKey,
                disabled = feedback != FeedbackType.NONE,
                negativeEnabled = negativeEnabled,
                showFraction = showFraction,
                showDecimal = showDecimal,
                showScientific = showScientific,
                isExponentActive = isExponentActive,
                hapticFeedbackEnabled = hapticFeedbackEnabled,
                onKeyPressSound = onKeyPressSound,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
