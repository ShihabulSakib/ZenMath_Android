package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PeriodicElement
import com.example.data.PeriodicPreferences
import com.example.data.PeriodicProgressData
import com.example.data.PeriodicTableData
import com.example.domain.PeriodicDeckFilter
import com.example.domain.PeriodicGroupAnswer
import com.example.domain.PeriodicPracticeMode
import com.example.domain.PeriodicQuestionKind
import com.example.domain.PeriodicQuizEngine
import com.example.domain.PeriodicTopic
import com.example.domain.PeriodicTypingInput
import com.example.ui.PeriodicSessionState
import com.example.ui.components.PeriodicElementDetailSheet
import com.example.ui.components.PeriodicMiniGrid
import com.example.ui.components.ZenProgressBar
import com.example.ui.components.ZenToggle
import com.example.ui.components.hapticClickable
import com.example.ui.components.mathGrid
import com.example.ui.components.pressScale
import com.example.ui.components.rememberKeypadHaptics
import com.example.ui.theme.ZenTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodicSetupScreen(
    progressData: PeriodicProgressData,
    onUpdatePrefs: ((PeriodicPreferences) -> PeriodicPreferences) -> Unit,
    onStartSession: () -> Unit,
    onStartWeakDrill: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val prefs = progressData.prefs
    val deck = remember(prefs.launcherDeck, prefs.launcherTag, progressData.stats) {
        PeriodicQuizEngine.buildDeck(
            filter = prefs.launcherDeck,
            tag = prefs.launcherTag,
            stats = progressData.stats
        )
    }
    val weakList = remember(progressData.stats) { PeriodicQuizEngine.weakList(progressData.stats) }
    val canStart = deck.isNotEmpty() &&
        (prefs.launcherMode == PeriodicPracticeMode.POSITION || prefs.launcherTopics.isNotEmpty())

    val totalSeen = remember(progressData.stats) { progressData.stats.values.sumOf { it.seen } }
    val totalCorrect = remember(progressData.stats) { progressData.stats.values.sumOf { it.correct } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .testTag("periodic_setup_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textMain
                )
            }
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = "Periodic Table Practice",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textMain
                )
                Text(
                    text = "59 Essential HSC Elements • Leitner Spaced Repetition",
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Leitner Mastery Banner (when user has practiced)
            if (totalSeen > 0 || weakList.isNotEmpty()) {
                item {
                    val acc = if (totalSeen > 0) "${(totalCorrect * 100) / totalSeen}%" else "—"
                    val cardShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "LEITNER MASTERY",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "$acc accuracy • $totalSeen answered • ${weakList.size} weak",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMain,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (weakList.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onStartWeakDrill,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Drill Weak (${weakList.size})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. Mode
            item {
                PeriodicSectionHeader("1. PRACTICE MODE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeriodicPracticeMode.entries.forEach { m ->
                        val selected = prefs.launcherMode == m
                        val lbl = if (m == PeriodicPracticeMode.MCQ) "MCQ (${prefs.optionCount})" else m.label
                        SegmentedSetupChip(
                            label = lbl,
                            selected = selected,
                            onClick = { onUpdatePrefs { it.copy(launcherMode = m) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Topics (not shown in Position mode)
            if (prefs.launcherMode != PeriodicPracticeMode.POSITION) {
                item {
                    PeriodicSectionHeader("2. QUESTION TOPICS")
                    val availableTopics = remember(prefs.launcherMode) {
                        if (prefs.launcherMode == PeriodicPracticeMode.TYPING) {
                            PeriodicTopic.entries.filter { it != PeriodicTopic.POSITION && it != PeriodicTopic.CELL }
                        } else {
                            PeriodicTopic.entries
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableTopics.forEach { topic ->
                            val selected = topic in prefs.launcherTopics
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) colors.primary else colors.card)
                                    .border(
                                        1.dp,
                                        if (selected) colors.primary else colors.cardBorder,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable {
                                        onUpdatePrefs { p ->
                                            val next = if (topic in p.launcherTopics) {
                                                p.launcherTopics - topic
                                            } else {
                                                p.launcherTopics + topic
                                            }
                                            p.copy(launcherTopics = next.ifEmpty { setOf(topic) })
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = topic.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onPrimary else colors.textMain
                                )
                            }
                        }
                    }
                }
            }

            // 3. Deck Filter
            item {
                PeriodicSectionHeader("3. DECK FILTER (${deck.size} ELEMENTS)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeriodicDeckFilter.entries.forEach { f ->
                        val selected = prefs.launcherDeck == f
                        SegmentedSetupChip(
                            label = f.label,
                            selected = selected,
                            onClick = { onUpdatePrefs { it.copy(launcherDeck = f) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (prefs.launcherDeck == PeriodicDeckFilter.TAG) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PeriodicTableData.allTags.forEach { tag ->
                            val selected = prefs.launcherTag == tag
                            val count = PeriodicTableData.elements.count { tag in it.examTags }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) colors.primary else colors.card)
                                    .border(
                                        1.dp,
                                        if (selected) colors.primary else colors.cardBorder,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { onUpdatePrefs { it.copy(launcherTag = tag) } }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "${PeriodicTableData.tagLabels[tag] ?: tag} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) colors.onPrimary else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (deck.isEmpty()) {
                    Text(
                        text = "No elements match this filter yet — practice All 59 first.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.incorrect,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            // 4. Session Length
            item {
                PeriodicSectionHeader("4. SESSION LENGTH")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10 to "10", 20 to "20", 40 to "40", 0 to "Endless").forEach { (len, label) ->
                        SegmentedSetupChip(
                            label = label,
                            selected = prefs.launcherLength == len,
                            onClick = { onUpdatePrefs { it.copy(launcherLength = len) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Quick Drill Options
            item {
                PeriodicSectionHeader("5. DRILL OPTIONS")
                val cardShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Options per MCQ",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMain
                                )
                                Text(
                                    text = "4 (2×2) or 6 (2×3) choices",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(4, 6).forEach { count ->
                                    val on = prefs.optionCount == count
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (on) colors.primary else colors.surface)
                                            .border(1.dp, if (on) colors.primary else colors.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable { onUpdatePrefs { it.copy(optionCount = count) } }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (on) colors.onPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        PeriodicSetupToggleRow(
                            title = "Classical groups (IA, IIB…)",
                            subtitle = "Show Roman group in brackets",
                            checked = prefs.showClassical,
                            onCheckedChange = { v -> onUpdatePrefs { it.copy(showClassical = v) } }
                        )
                        PeriodicSetupToggleRow(
                            title = "HSC 41 d-block rule",
                            subtitle = "La, Ac, Th count as d-block in detail sheet",
                            checked = prefs.hscBlocks,
                            onCheckedChange = { v -> onUpdatePrefs { it.copy(hscBlocks = v) } }
                        )
                        PeriodicSetupToggleRow(
                            title = "Auto-advance after answer",
                            subtitle = "Automatically move to next question after 1.2s",
                            checked = prefs.autoAdvance,
                            onCheckedChange = { v -> onUpdatePrefs { it.copy(autoAdvance = v) } }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Fixed bottom CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = onStartSession,
                enabled = canStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("periodic_start_btn")
            ) {
                Text(
                    text = "Start Practice (${deck.size} elements)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun PeriodicGameScreen(
    session: PeriodicSessionState,
    prefs: PeriodicPreferences,
    showStreak: Boolean,
    hapticFeedbackEnabled: Boolean,
    stats: Map<String, com.example.domain.ElementMastery>,
    onAnswerMcq: (Int) -> Unit,
    onSelectPeriod: (Int) -> Unit,
    onSelectGroup: (PeriodicGroupAnswer) -> Unit,
    onSubmitTyping: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onEndSession: () -> Unit,
    onKeyPressSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val q = session.currentQuestion ?: return
    val ans = session.answered
    val haptics = rememberKeypadHaptics()

    var inspectElement by remember { mutableStateOf<PeriodicElement?>(null) }
    var typedText by remember(q.id) { mutableStateOf("") }

    LaunchedEffect(session.answeredCount, ans?.isCorrect) {
        if (ans != null && !ans.isCorrect && hapticFeedbackEnabled) {
            haptics.performKeyPress(enabled = true)
        }
    }

    val feedbackBg by animateColorAsState(
        targetValue = when {
            ans == null -> colors.surface
            ans.isCorrect -> colors.correct.copy(alpha = 0.08f)
            else -> colors.incorrect.copy(alpha = 0.08f)
        },
        label = "periodic_feedback_bg"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(feedbackBg)
            .testTag("periodic_game_screen")
    ) {
        // Header: progress bar + Q counter / Stopwatch / Streak + End
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (session.length > 0) {
                ZenProgressBar(
                    value = session.index + 1,
                    max = session.length,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val totalLabel = if (session.length > 0) session.length.toString() else "∞"
                Text(
                    text = "Q ${session.index + 1}/$totalLabel · ${session.correctCount}/${session.answeredCount}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textSecondary,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                val stopwatchStr = String.format(Locale.US, "%.1fs", session.questionElapsedMs / 1000f)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Stopwatch",
                            tint = colors.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stopwatchStr,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = colors.textMain
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showStreak && session.streak > 1) {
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
                                text = session.streak.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = colors.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onEndSession() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "End",
                            tint = colors.textSecondary.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "End",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        // Scrollable Body: Prompt + Controls + Feedback
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Prompt Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card.copy(alpha = 0.6f))
                    .mathGrid(colors.cardBorder)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = q.ask,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (q.cell != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        PeriodicMiniGrid(
                            targetRow = q.cell.row,
                            targetCol = q.cell.col
                        )
                    } else {
                        Text(
                            text = q.prompt,
                            fontSize = if (q.prompt.length > 8) 30.sp else 46.sp,
                            fontWeight = FontWeight.Black,
                            color = colors.textMain,
                            textAlign = TextAlign.Center
                        )
                        if (q.sub.isNotBlank()) {
                            Text(
                                text = q.sub,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Answer Controls
            when (q.kind) {
                PeriodicQuestionKind.MCQ -> {
                    val rows = q.options.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEachIndexed { rIdx, rowOpts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowOpts.forEachIndexed { cIdx, opt ->
                                    val optIdx = rIdx * 2 + cIdx
                                    val isCorrectOpt = optIdx == q.correctIndex
                                    val isChosen = ans?.chosenIndex == optIdx
                                    val cardBg = when {
                                        ans != null && isCorrectOpt -> colors.correct.copy(alpha = 0.2f)
                                        ans != null && !ans.isCorrect && isChosen -> colors.incorrect.copy(alpha = 0.2f)
                                        else -> colors.card
                                    }
                                    val borderCol = when {
                                        ans != null && isCorrectOpt -> colors.correct
                                        ans != null && !ans.isCorrect && isChosen -> colors.incorrect
                                        else -> colors.cardBorder
                                    }
                                    val shape = RoundedCornerShape(16.dp)
                                    val interaction = remember { MutableInteractionSource() }
                                    val prefix = when {
                                        ans != null && isCorrectOpt -> "✓ "
                                        ans != null && !ans.isCorrect && isChosen -> "✗ "
                                        else -> ""
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 60.dp)
                                            .pressScale(interaction)
                                            .clip(shape)
                                            .background(cardBg)
                                            .border(1.5.dp, borderCol, shape)
                                            .hapticClickable(
                                                enabled = ans == null,
                                                hapticEnabled = hapticFeedbackEnabled,
                                                haptics = haptics,
                                                interactionSource = interaction,
                                                indication = ripple(color = colors.primary.copy(alpha = 0.2f)),
                                                onPressSound = onKeyPressSound,
                                                onClick = { onAnswerMcq(optIdx) }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                            .testTag("periodic_mcq_$optIdx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$prefix$opt",
                                            fontSize = if (opt.length > 14) 13.sp else 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textMain,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                if (rowOpts.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                PeriodicQuestionKind.POSITION -> {
                    val cardShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "PERIOD (1–7)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = colors.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..7).forEach { p ->
                                    val isSelected = session.selectedPeriod == p
                                    val isExpected = q.expectedPeriod == p
                                    val bg = when {
                                        ans != null && isExpected -> colors.correct.copy(alpha = 0.22f)
                                        ans != null && isSelected && !isExpected -> colors.incorrect.copy(alpha = 0.22f)
                                        isSelected -> colors.primary
                                        else -> colors.surface
                                    }
                                    val bd = when {
                                        ans != null && isExpected -> colors.correct
                                        ans != null && isSelected && !isExpected -> colors.incorrect
                                        isSelected -> colors.primary
                                        else -> colors.cardBorder
                                    }
                                    val fg = if (ans == null && isSelected) colors.onPrimary else colors.textMain
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .border(1.2.dp, bd, RoundedCornerShape(10.dp))
                                            .clickable(enabled = ans == null) { onSelectPeriod(p) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "P$p",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fg
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "GROUP (1–18 OR F-SERIES)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = colors.textSecondary
                            )

                            listOf(1..9, 10..18).forEach { range ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    range.forEach { g ->
                                        val grpAnswer = PeriodicGroupAnswer.Iupac(g)
                                        val isSelected = session.selectedGroup == grpAnswer
                                        val isExpected = q.expectedGroup == grpAnswer
                                        val bg = when {
                                            ans != null && isExpected -> colors.correct.copy(alpha = 0.22f)
                                            ans != null && isSelected && !isExpected -> colors.incorrect.copy(alpha = 0.22f)
                                            isSelected -> colors.primary
                                            else -> colors.surface
                                        }
                                        val bd = when {
                                            ans != null && isExpected -> colors.correct
                                            ans != null && isSelected && !isExpected -> colors.incorrect
                                            isSelected -> colors.primary
                                            else -> colors.cardBorder
                                        }
                                        val fg = if (ans == null && isSelected) colors.onPrimary else colors.textMain
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(bg)
                                                .border(1.2.dp, bd, RoundedCornerShape(9.dp))
                                                .clickable(enabled = ans == null) { onSelectGroup(grpAnswer) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = g.toString(),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fg
                                                )
                                                if (prefs.showClassical) {
                                                    val cls = PeriodicTableData.classicalGroups.getOrNull(g).orEmpty()
                                                    Text(
                                                        text = cls,
                                                        fontSize = 8.sp,
                                                        color = fg.copy(alpha = 0.75f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    PeriodicGroupAnswer.Lanthanoid to PeriodicQuizEngine.LAN,
                                    PeriodicGroupAnswer.Actinoid to PeriodicQuizEngine.ACT
                                ).forEach { (grpAnswer, label) ->
                                    val isSelected = session.selectedGroup == grpAnswer
                                    val isExpected = q.expectedGroup == grpAnswer
                                    val bg = when {
                                        ans != null && isExpected -> colors.correct.copy(alpha = 0.22f)
                                        ans != null && isSelected && !isExpected -> colors.incorrect.copy(alpha = 0.22f)
                                        isSelected -> colors.primary
                                        else -> colors.surface
                                    }
                                    val bd = when {
                                        ans != null && isExpected -> colors.correct
                                        ans != null && isSelected && !isExpected -> colors.incorrect
                                        isSelected -> colors.primary
                                        else -> colors.cardBorder
                                    }
                                    val fg = if (ans == null && isSelected) colors.onPrimary else colors.textMain
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .border(1.2.dp, bd, RoundedCornerShape(10.dp))
                                            .clickable(enabled = ans == null) { onSelectGroup(grpAnswer) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PeriodicQuestionKind.TYPING -> {
                    val kbType = when (q.typingInputType) {
                        PeriodicTypingInput.NUMERIC -> KeyboardType.Number
                        PeriodicTypingInput.DECIMAL -> KeyboardType.Decimal
                        PeriodicTypingInput.TEXT -> KeyboardType.Text
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = ans?.typedInput ?: typedText,
                            onValueChange = { if (ans == null) typedText = it },
                            enabled = ans == null,
                            singleLine = true,
                            placeholder = { Text("Your answer…", color = colors.textSecondary) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = kbType,
                                imeAction = ImeAction.Done,
                                autoCorrectEnabled = false
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (ans == null) onSubmitTyping(typedText) }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.cardBorder,
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                disabledContainerColor = colors.card,
                                focusedTextColor = colors.textMain,
                                unfocusedTextColor = colors.textMain,
                                disabledTextColor = colors.textMain
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("periodic_typing_input")
                        )

                        if (ans == null) {
                            Button(
                                onClick = { onSubmitTyping(typedText) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text(
                                    text = "Check",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Feedback + Next
            if (ans != null) {
                val fbColor = if (ans.isCorrect) colors.correct else colors.incorrect
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(fbColor.copy(alpha = 0.14f))
                        .border(1.dp, fbColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (ans.isCorrect) Icons.Default.CheckCircle else Icons.Default.Close,
                                contentDescription = null,
                                tint = fbColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (ans.isCorrect) "Correct!" else "Not quite — ${ans.headline}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textMain
                            )
                        }
                        Text(
                            text = q.explain,
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { inspectElement = q.element }) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Element Sheet",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onNextQuestion,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("periodic_next_btn")
                ) {
                    Text(
                        text = if (session.length > 0 && session.answeredCount >= session.length) {
                            "See Results"
                        } else {
                            "Next →"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    inspectElement?.let { el ->
        PeriodicElementDetailSheet(
            element = el,
            mastery = stats[el.symbol],
            prefs = prefs,
            onDismiss = { inspectElement = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodicResultsScreen(
    session: PeriodicSessionState,
    prefs: PeriodicPreferences,
    stats: Map<String, com.example.domain.ElementMastery>,
    onDrillMissed: () -> Unit,
    onPracticeAgain: () -> Unit,
    onChangeSetup: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val total = session.answeredCount
    val score = session.correctCount
    val pct = if (total > 0) (score.toFloat() / total.toFloat()) * 100f else 0f
    val totalTimeSec = session.questionResults.sumOf { it.timeTaken }
    val avgTime = if (session.questionResults.isNotEmpty()) {
        totalTimeSec.toFloat() / session.questionResults.size.toFloat()
    } else 0f
    val missedDistinct = remember(session.missedSymbols) { session.missedSymbols.distinct() }

    var inspectElement by remember { mutableStateOf<PeriodicElement?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = 24.dp)
            .testTag("periodic_results_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "PERIODIC SESSION RESULTS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                color = colors.textSecondary.copy(alpha = 0.7f)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val heroShape = RoundedCornerShape(24.dp)
            val animatedPct by animateFloatAsState(
                targetValue = (pct / 100f).coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 700),
                label = "periodic_score_ring"
            )
            val ringColor = when {
                pct >= 80f -> colors.correct
                pct >= 50f -> colors.primary
                else -> colors.incorrect
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .clip(heroShape)
                    .background(colors.card)
                    .mathGrid(colors.cardBorder, cell = 20.dp, strokeAlpha = 0.3f)
                    .border(1.dp, colors.cardBorder, heroShape)
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = session.mode.label.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        color = colors.textSecondary.copy(alpha = 0.65f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier.size(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 10.dp.toPx()
                            drawArc(
                                color = colors.cardBorder,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedPct,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = score.toString(),
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = colors.textMain
                            )
                            Text(
                                text = " / $total",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = colors.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ringColor.copy(alpha = 0.1f))
                            .border(1.dp, ringColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stars,
                                contentDescription = null,
                                tint = ringColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${pct.toInt()}% ACCURACY · STREAK ${session.bestStreak}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = ringColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PeriodicStatCard(
                    icon = Icons.Default.Timer,
                    title = "TOTAL TIME",
                    value = "${totalTimeSec}s",
                    modifier = Modifier.weight(1f)
                )
                PeriodicStatCard(
                    icon = Icons.Default.Speed,
                    title = "AVG. TIME",
                    value = String.format(Locale.US, "%.1fs", avgTime),
                    modifier = Modifier.weight(1f)
                )
            }

            if (session.questionResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.cardBorder),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    session.questionResults.forEach { r ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .background(if (r.isCorrect) colors.correct else colors.incorrect.copy(alpha = 0.45f))
                        )
                    }
                }
            }

            if (missedDistinct.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MISSED ELEMENTS (${missedDistinct.size}) — TAP TO INSPECT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            color = colors.textSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            missedDistinct.forEach { sym ->
                                val el = PeriodicTableData.bySymbol[sym]
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.incorrect.copy(alpha = 0.12f))
                                        .border(1.dp, colors.incorrect.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                                        .clickable { if (el != null) inspectElement = el }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (el != null) "${el.symbol} · ${el.name}" else sym,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textMain
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (missedDistinct.isNotEmpty()) {
                OutlinedButton(
                    onClick = onDrillMissed,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, colors.incorrect.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.incorrect.copy(alpha = 0.08f),
                        contentColor = colors.incorrect
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "DRILL MISSED (${missedDistinct.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                        color = colors.incorrect
                    )
                }
            }

            Button(
                onClick = onPracticeAgain,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PRACTICE AGAIN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onChangeSetup,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = "SETUP",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = colors.textMain
                    )
                }
                OutlinedButton(
                    onClick = onMenu,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = colors.textMain,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MENU",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = colors.textMain
                    )
                }
            }
        }
    }

    inspectElement?.let { el ->
        PeriodicElementDetailSheet(
            element = el,
            mastery = stats[el.symbol],
            prefs = prefs,
            onDismiss = { inspectElement = null }
        )
    }
}

@Composable
private fun PeriodicSectionHeader(title: String) {
    val colors = ZenTheme.colors
    Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.5.sp,
        color = colors.textSecondary.copy(alpha = 0.7f),
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SegmentedSetupChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(if (selected) colors.primary else colors.card)
            .border(1.dp, if (selected) colors.primary else colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) colors.onPrimary else colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PeriodicSetupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ZenTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMain
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = colors.textSecondary
            )
        }
        ZenToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PeriodicStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.cardBorder, cardShape)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = colors.textSecondary.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = colors.textMain
            )
        }
    }
}
