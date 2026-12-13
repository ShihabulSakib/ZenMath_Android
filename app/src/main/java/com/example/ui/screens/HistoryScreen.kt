package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import com.example.data.QuestionRecordEntity
import com.example.data.SessionEntity
import com.example.domain.GameMode
import com.example.ui.components.RichTextHelper
import com.example.ui.theme.ZenTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private val MODE_FILTERS = listOf(
    "all",
    "addition",
    "subtraction",
    "multiplication",
    "division",
    "mixed",
    "multiplication-table",
    "factor-finding",
    "square",
    "cubes-and-powers",
    "fraction",
    "percentage",
    "approximation",
    "number-series",
    "ratio",
    "chain-calculation",
    "memory-tables",
    "scientific-notation",
    "ph-poh",
    "composite-logs-roots",
    "constants",
    "periodic-table",
    "atomic-masses",
    "unit-conversions",
    "speed-round",
    "weak-spots",
    "mistake-review"
)

@Composable
fun HistoryScreen(
    sessions: List<SessionEntity>,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allQuestions: List<QuestionRecordEntity> = emptyList()
) {
    val colors = ZenTheme.colors
    var expandedSessionId by remember { mutableStateOf<String?>(null) }
    val questionsBySession = remember(allQuestions) { allQuestions.groupBy { it.sessionId } }

    val filteredSessions = remember(sessions, selectedFilter) {
        if (selectedFilter == "all") sessions else sessions.filter { it.mode == selectedFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .testTag("history_screen")
    ) {
        // Sticky Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "History",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textMain,
                letterSpacing = (-0.5).sp
            )
        }

        // Horizontal filter bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MODE_FILTERS) { filterKey ->
                val isSelected = filterKey == selectedFilter
                val filterLabel = if (filterKey == "all") {
                    "All"
                } else {
                    GameMode.entries.find { it.id == filterKey }?.displayName
                        ?: filterKey.replace("-", " ").replaceFirstChar { it.uppercase() }
                }
                val shape = RoundedCornerShape(16.dp)

                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (isSelected) colors.primary else colors.card)
                        .border(1.dp, if (isSelected) colors.primary else colors.cardBorder, shape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = colors.primary.copy(alpha = 0.2f)),
                            onClick = { onFilterChange(filterKey) }
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = filterLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) colors.onPrimary else colors.textSecondary
                    )
                }
            }
        }

        // Session list or empty state
        if (filteredSessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                        tint = colors.textSecondary.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No sessions found",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredSessions) { session ->
                    val accuracy = if (session.totalQuestions > 0) {
                        (session.correct.toFloat() / session.totalQuestions.toFloat()) * 100f
                    } else 0f

                    val formattedDate = try {
                        val parsed = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).parse(session.date)
                        SimpleDateFormat("MMM d, hh:mm a", Locale.US).format(parsed ?: Date())
                    } catch (e: Exception) {
                        session.date.take(10)
                    }

                    val cardShape = RoundedCornerShape(18.dp)
                    val isExpanded = expandedSessionId == session.id
                    val sessionQuestions = questionsBySession[session.id].orEmpty()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .clickable {
                                expandedSessionId = if (isExpanded) null else session.id
                            }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (session.sessionType == SessionEntity.SESSION_TYPE_MISTAKE_REVIEW) {
                                            "Mistake Review"
                                        } else {
                                            GameMode.entries.find { it.id == session.mode }?.displayName
                                                ?: session.mode.replace("-", " ").replaceFirstChar { it.uppercase() }
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textMain
                                    )
                                    session.scopeLabel.takeIf { it.isNotBlank() }?.let { scope ->
                                        Text(
                                            text = scope,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primary,
                                            modifier = Modifier.padding(top = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = formattedDate,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = session.correct.toString(),
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            color = colors.textMain
                                        )
                                        Text(
                                            text = "/${session.totalQuestions}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = colors.textSecondary,
                                            modifier = Modifier.padding(bottom = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = "${accuracy.toInt()}%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (accuracy >= 80f) colors.correct else if (accuracy >= 50f) colors.primary else colors.incorrect
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = String.format("%.1fs avg", session.avgTimeMs / 1000.0),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = session.difficulty.replaceFirstChar { it.uppercase() },
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${session.duration.toInt()}s total",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.textSecondary
                                )
                            }

                            AnimatedVisibility(visible = isExpanded && sessionQuestions.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sessionQuestions.forEach { q ->
                                        val qDisplay = q.questionText.ifBlank { "${q.num1.toInt()} ${q.operation} ${q.num2.toInt()}" }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = RichTextHelper.formatMathText(qDisplay),
                                                fontSize = 12.sp,
                                                fontFamily = RichTextHelper.MathFontFamily,
                                                color = colors.textMain,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = RichTextHelper.formatMathText(
                                                    if (q.isCorrect) "✓ ${q.correctAnswer}" else "✗ ${q.userAnswer ?: "—"} (${q.correctAnswer})"
                                                ),
                                                fontSize = 11.sp,
                                                fontFamily = RichTextHelper.MathFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (q.isCorrect) colors.correct else colors.incorrect
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(84.dp))
                }
            }
        }
    }
}
