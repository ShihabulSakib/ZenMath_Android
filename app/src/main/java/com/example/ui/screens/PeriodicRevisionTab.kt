package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MassSource
import com.example.data.PeriodicElement
import com.example.data.PeriodicPreferences
import com.example.data.PeriodicProgressData
import com.example.data.PeriodicTableData
import com.example.data.PeriodicTableShow
import com.example.domain.ElementMastery
import com.example.domain.PeriodicQuizEngine
import com.example.ui.components.InteractivePeriodicTableGrid
import com.example.ui.components.PeriodicElementDetailSheet
import com.example.ui.components.PeriodicLegendCard
import com.example.ui.components.periodicCategoryColors
import com.example.ui.theme.ZenTheme

private enum class PeriodicRevisionSubTab(val label: String) {
    TABLE("Periodic Table"),
    MASTERY("Mastery & All 59")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodicRevisionTab(
    progressData: PeriodicProgressData,
    onUpdatePrefs: ((PeriodicPreferences) -> PeriodicPreferences) -> Unit,
    onDrillWeak: () -> Unit,
    onOpenPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val prefs = progressData.prefs
    var subTab by remember { mutableStateOf(PeriodicRevisionSubTab.TABLE) }
    var selectedElement by remember { mutableStateOf<PeriodicElement?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("periodic_revision_tab")
    ) {
        // Sub-tab switcher: Periodic Table | Mastery & All 59
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PeriodicRevisionSubTab.entries.forEach { tab ->
                val active = subTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.primary.copy(alpha = 0.16f) else colors.card)
                        .border(
                            1.dp,
                            if (active) colors.primary else colors.cardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { subTab = tab },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) colors.primary else colors.textSecondary
                    )
                }
            }
        }

        if (subTab == PeriodicRevisionSubTab.TABLE) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    // Display mode + Zoom + Legend + HSC rule controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PeriodicTableShow.entries.forEach { mode ->
                            val on = prefs.tableShow == mode
                            SmallControlPill(
                                label = mode.label,
                                selected = on,
                                onClick = { onUpdatePrefs { it.copy(tableShow = mode) } }
                            )
                        }
                        SmallControlPill(
                            label = if (prefs.tableZoom2x) "2×" else "1×",
                            selected = prefs.tableZoom2x,
                            onClick = { onUpdatePrefs { it.copy(tableZoom2x = !it.tableZoom2x) } }
                        )
                        SmallControlPill(
                            label = "Legend",
                            selected = prefs.showLegend,
                            onClick = { onUpdatePrefs { it.copy(showLegend = !it.showLegend) } }
                        )
                        SmallControlPill(
                            label = if (prefs.hscBlocks) "HSC 41-d" else "IUPAC",
                            selected = prefs.hscBlocks,
                            onClick = { onUpdatePrefs { it.copy(hscBlocks = !it.hscBlocks) } }
                        )
                    }
                }

                item {
                    InteractivePeriodicTableGrid(
                        tableShow = prefs.tableShow,
                        zoom2x = prefs.tableZoom2x,
                        onElementClick = { selectedElement = it }
                    )
                }

                if (prefs.showLegend) {
                    item {
                        PeriodicLegendCard()
                    }
                }

                item {
                    Text(
                        text = "Tap any highlighted tile (59 essential HSC elements) for exam atomic mass, block rules, and tags.",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Button(
                        onClick = onOpenPractice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Practice Periodic Drills",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(84.dp)) }
            }
        } else {
            val stats = progressData.stats
            val totalSeen = remember(stats) { stats.values.sumOf { it.seen } }
            val totalCorrect = remember(stats) { stats.values.sumOf { it.correct } }
            val accLabel = if (totalSeen > 0) "${(totalCorrect * 100) / totalSeen}%" else "—"
            val weakRows = remember(stats) { PeriodicQuizEngine.weakList(stats, 12) }

            val filteredElements = remember(searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) PeriodicTableData.elements
                else PeriodicTableData.elements.filter { el ->
                    el.symbol.lowercase().contains(q) ||
                        el.name.lowercase().contains(q) ||
                        el.alternateNames.any { it.lowercase().contains(q) } ||
                        el.atomicNumber.toString() == q ||
                        PeriodicQuizEngine.fmtMass(el.atomicMass).contains(q) ||
                        el.examTags.any { (PeriodicTableData.tagLabels[it] ?: it).lowercase().contains(q) }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 3-stat summary
                item {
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
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MasteryStatCol("ACCURACY", accLabel)
                            MasteryStatCol("ANSWERED", totalSeen.toString())
                            MasteryStatCol("BEST STREAK", progressData.bestStreak.toString())
                        }
                    }
                }

                // Weak elements (Leitner Box 1)
                item {
                    val cardShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "WEAK ELEMENTS (BOX 1)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                    color = colors.textSecondary
                                )
                                OutlinedButton(
                                    onClick = onDrillWeak,
                                    enabled = weakRows.isNotEmpty(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "Drill Weak (${weakRows.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (weakRows.isNotEmpty()) colors.primary else colors.textSecondary
                                    )
                                }
                            }

                            if (weakRows.isEmpty()) {
                                Text(
                                    text = "No weak elements yet. Missed questions move an element to Leitner Box 1.",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    weakRows.forEach { w ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(colors.surface)
                                                .border(1.dp, colors.cardBorder, RoundedCornerShape(999.dp))
                                                .clickable { selectedElement = w.element }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "${w.element.symbol} · ${(w.accuracy * 100).toInt()}%",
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
                }

                // Search filter
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        },
                        placeholder = {
                            Text("Search 59 elements (symbol, name, Z, mass, tag)…", fontSize = 12.sp)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.cardBorder,
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedTextColor = colors.textMain,
                            unfocusedTextColor = colors.textMain
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // All 59 elements table card
                item {
                    val cardShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ELEMENT (${filteredElements.size}/59)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = colors.textSecondary.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "EXAM MASS · LEITNER",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = colors.textSecondary.copy(alpha = 0.7f)
                                )
                            }

                            filteredElements.forEachIndexed { idx, el ->
                                val mastery = stats[el.symbol] ?: ElementMastery()
                                val (bg, fg) = periodicCategoryColors(el.category, colors.isDark)
                                val massStr = PeriodicQuizEngine.fmtMass(el.atomicMass) +
                                    if (el.massSource == MassSource.DERIVED) "†" else ""
                                val boxText = if (mastery.seen > 0) {
                                    "Box ${PeriodicQuizEngine.minBox(mastery)} (${mastery.correct}/${mastery.seen})"
                                } else {
                                    "Unseen"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (idx % 2 == 1) colors.surface.copy(alpha = 0.35f) else colors.card)
                                        .clickable { selectedElement = el }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(bg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = el.symbol,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                color = fg
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "${el.name} (Z=${el.atomicNumber})",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textMain
                                            )
                                            Text(
                                                text = PeriodicQuizEngine.posText(
                                                    el.period,
                                                    PeriodicQuizEngine.groupLabel(el, prefs.showClassical)
                                                ),
                                                fontSize = 11.sp,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$massStr g/mol",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            color = colors.primary
                                        )
                                        Text(
                                            text = boxText,
                                            fontSize = 11.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(84.dp)) }
            }
        }
    }

    selectedElement?.let { el ->
        PeriodicElementDetailSheet(
            element = el,
            mastery = progressData.stats[el.symbol],
            prefs = prefs,
            onDismiss = { selectedElement = null }
        )
    }
}

@Composable
private fun SmallControlPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = ZenTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.primary else colors.card)
            .border(1.dp, if (selected) colors.primary else colors.cardBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) colors.onPrimary else colors.textSecondary
        )
    }
}

@Composable
private fun MasteryStatCol(label: String, value: String) {
    val colors = ZenTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = colors.primary
        )
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            color = colors.textSecondary
        )
    }
}
