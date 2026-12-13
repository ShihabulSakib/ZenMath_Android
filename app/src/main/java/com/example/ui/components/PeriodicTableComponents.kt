package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ElementCategory
import com.example.data.MassSource
import com.example.data.OtherCell
import com.example.data.PeriodicElement
import com.example.data.PeriodicMassDisplay
import com.example.data.PeriodicPreferences
import com.example.data.PeriodicTableData
import com.example.data.PeriodicTableShow
import com.example.data.SeriesPlaceholder
import com.example.domain.ElementMastery
import com.example.domain.PeriodicQuizEngine
import com.example.ui.theme.ZenTheme

fun periodicCategoryColors(category: ElementCategory, isDark: Boolean): Pair<Color, Color> {
    return if (isDark) {
        when (category) {
            ElementCategory.ALKALI_METAL -> Color(0xFF7F1D3A) to Color(0xFFFFE4E6)
            ElementCategory.ALKALINE_EARTH_METAL -> Color(0xFF7C2D12) to Color(0xFFFFEDD5)
            ElementCategory.TRANSITION_METAL -> Color(0xFF0C4A6E) to Color(0xFFE0F2FE)
            ElementCategory.POST_TRANSITION_METAL -> Color(0xFF334155) to Color(0xFFF1F5F9)
            ElementCategory.METALLOID -> Color(0xFF713F12) to Color(0xFFFEF3C7)
            ElementCategory.REACTIVE_NONMETAL -> Color(0xFF14532D) to Color(0xFFDCFCE7)
            ElementCategory.HALOGEN -> Color(0xFF064E3B) to Color(0xFFD1FAE5)
            ElementCategory.NOBLE_GAS -> Color(0xFF4C1D95) to Color(0xFFEDE9FE)
            ElementCategory.LANTHANOID -> Color(0xFF701A75) to Color(0xFFFAE8FF)
            ElementCategory.ACTINOID -> Color(0xFF831843) to Color(0xFFFCE7F3)
        }
    } else {
        when (category) {
            ElementCategory.ALKALI_METAL -> Color(0xFFFECDD3) to Color(0xFF4C0519)
            ElementCategory.ALKALINE_EARTH_METAL -> Color(0xFFFED7AA) to Color(0xFF431407)
            ElementCategory.TRANSITION_METAL -> Color(0xFFBAE6FD) to Color(0xFF082F49)
            ElementCategory.POST_TRANSITION_METAL -> Color(0xFFCBD5E1) to Color(0xFF0F172A)
            ElementCategory.METALLOID -> Color(0xFFFDE68A) to Color(0xFF451A03)
            ElementCategory.REACTIVE_NONMETAL -> Color(0xFFBBF7D0) to Color(0xFF052E16)
            ElementCategory.HALOGEN -> Color(0xFFA7F3D0) to Color(0xFF022C22)
            ElementCategory.NOBLE_GAS -> Color(0xFFDDD6FE) to Color(0xFF2E1065)
            ElementCategory.LANTHANOID -> Color(0xFFF5D0FE) to Color(0xFF4A044E)
            ElementCategory.ACTINOID -> Color(0xFFFBCFE8) to Color(0xFF500724)
        }
    }
}

private sealed interface GridCellItem {
    data class Essential(val element: PeriodicElement) : GridCellItem
    data class Dimmed(val cell: OtherCell) : GridCellItem
    data class Series(val placeholder: SeriesPlaceholder) : GridCellItem
}

private val gridLookup: Map<Pair<Int, Int>, GridCellItem> by lazy {
    buildMap {
        for (el in PeriodicTableData.elements) {
            put(el.gridRow to el.gridCol, GridCellItem.Essential(el))
        }
        for (cell in PeriodicTableData.otherCells) {
            put(cell.gridRow to cell.gridCol, GridCellItem.Dimmed(cell))
        }
        for (p in PeriodicTableData.seriesPlaceholders) {
            put(p.gridRow to p.gridCol, GridCellItem.Series(p))
        }
    }
}

@Composable
fun InteractivePeriodicTableGrid(
    tableShow: PeriodicTableShow,
    zoom2x: Boolean,
    onElementClick: (PeriodicElement) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val cardShape = RoundedCornerShape(18.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.cardBorder, cardShape)
            .padding(8.dp)
            .testTag("periodic_table_grid")
    ) {
        val gap = if (zoom2x) 3.dp else 2.dp
        val fitTileWidth = ((maxWidth - gap * 17) / 18f).coerceAtLeast(16.dp)
        val tileWidth = if (zoom2x) 36.dp else fitTileWidth
        val tileHeight = if (zoom2x) 38.dp else (fitTileWidth * 1.08f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            for (row in 1..PeriodicTableData.GRID_ROWS) {
                if (row == PeriodicTableData.SPACER_ROW) {
                    Spacer(modifier = Modifier.height(6.dp))
                    continue
                }
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (col in 1..PeriodicTableData.GRID_COLUMNS) {
                        val item = gridLookup[row to col]
                        when (item) {
                            is GridCellItem.Essential -> {
                                val el = item.element
                                val (bg, fg) = periodicCategoryColors(el.category, colors.isDark)
                                val label = when (tableShow) {
                                    PeriodicTableShow.SYMBOLS -> el.symbol
                                    PeriodicTableShow.NUMBERS -> el.atomicNumber.toString()
                                    PeriodicTableShow.MASSES -> PeriodicQuizEngine.fmtMass(el.atomicMass)
                                }
                                val fontSize = when {
                                    zoom2x && tableShow == PeriodicTableShow.MASSES -> 10.sp
                                    zoom2x -> 13.sp
                                    tableShow == PeriodicTableShow.MASSES -> 6.5.sp
                                    else -> 8.5.sp
                                }
                                val shape = RoundedCornerShape(if (zoom2x) 5.dp else 3.dp)
                                val interaction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(width = tileWidth, height = tileHeight)
                                        .clip(shape)
                                        .background(bg)
                                        .border(0.75.dp, fg.copy(alpha = 0.25f), shape)
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = ripple(color = fg.copy(alpha = 0.25f)),
                                            onClick = { onElementClick(el) }
                                        )
                                        .testTag("pt_tile_${el.symbol}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = fontSize,
                                        fontWeight = FontWeight.Bold,
                                        color = fg,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            is GridCellItem.Dimmed -> {
                                val c = item.cell
                                val lbl = if (tableShow == PeriodicTableShow.NUMBERS) c.atomicNumber.toString() else c.symbol
                                val shape = RoundedCornerShape(if (zoom2x) 5.dp else 3.dp)
                                Box(
                                    modifier = Modifier
                                        .size(width = tileWidth, height = tileHeight)
                                        .clip(shape)
                                        .background(colors.surface.copy(alpha = if (colors.isDark) 0.5f else 0.7f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = if (zoom2x) 11.sp else 7.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textSecondary.copy(alpha = 0.45f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            is GridCellItem.Series -> {
                                val shape = RoundedCornerShape(if (zoom2x) 5.dp else 3.dp)
                                Box(
                                    modifier = Modifier
                                        .size(width = tileWidth, height = tileHeight)
                                        .clip(shape)
                                        .background(colors.surface)
                                        .border(0.75.dp, colors.cardBorder, shape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.placeholder.label,
                                        fontSize = if (zoom2x) 8.sp else 5.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            null -> {
                                Spacer(modifier = Modifier.size(width = tileWidth, height = tileHeight))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeriodicMiniGrid(
    targetRow: Int,
    targetCol: Int,
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("periodic_mini_grid"),
        contentAlignment = Alignment.Center
    ) {
        val gap = 2.dp
        val cellW = ((maxWidth - gap * 17) / 18f).coerceIn(10.dp, 18.dp)
        val cellH = (cellW * 0.85f).coerceAtLeast(10.dp)

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in 1..PeriodicTableData.GRID_ROWS) {
                if (row == PeriodicTableData.SPACER_ROW) {
                    Spacer(modifier = Modifier.height(4.dp))
                    continue
                }
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (col in 1..PeriodicTableData.GRID_COLUMNS) {
                        val item = gridLookup[row to col]
                        val isTarget = row == targetRow && col == targetCol
                        when {
                            isTarget -> {
                                Box(
                                    modifier = Modifier
                                        .size(width = cellW, height = cellH)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.primary)
                                        .border(1.5.dp, colors.textMain, RoundedCornerShape(3.dp))
                                )
                            }
                            item is GridCellItem.Essential -> {
                                Box(
                                    modifier = Modifier
                                        .size(width = cellW, height = cellH)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.textSecondary.copy(alpha = 0.35f))
                                )
                            }
                            item != null -> {
                                Box(
                                    modifier = Modifier
                                        .size(width = cellW, height = cellH)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.cardBorder.copy(alpha = 0.55f))
                                )
                            }
                            else -> {
                                Spacer(modifier = Modifier.size(width = cellW, height = cellH))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeriodicLegendCard(
    modifier: Modifier = Modifier
) {
    val colors = ZenTheme.colors
    val cardShape = RoundedCornerShape(16.dp)
    val categories = ElementCategory.entries

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.cardBorder, cardShape)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ELEMENT CATEGORIES",
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                color = colors.textSecondary.copy(alpha = 0.7f)
            )
            categories.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { cat ->
                        val (bg, fg) = periodicCategoryColors(cat, colors.isDark)
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg)
                                    .border(0.75.dp, fg.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = cat.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textMain
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeriodicElementDetailSheet(
    element: PeriodicElement,
    mastery: ElementMastery?,
    prefs: PeriodicPreferences,
    onDismiss: () -> Unit
) {
    val colors = ZenTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (badgeBg, badgeFg) = periodicCategoryColors(element.category, colors.isDark)

    val groupStr = if (element.isFSeries) {
        PeriodicQuizEngine.seriesOf(element)
    } else {
        "${element.iupacGroup} / ${element.classicalGroup}"
    }
    val activeBlock = if (prefs.hscBlocks) element.hscBlock else element.block
    val blockNote = if (element.block != element.hscBlock) {
        if (prefs.hscBlocks) {
            "${element.hscBlock}-block (HSC 41-d; IUPAC: ${element.block})"
        } else {
            "${element.block}-block (IUPAC; HSC: ${element.hscBlock})"
        }
    } else {
        "$activeBlock-block"
    }

    val isDerived = element.massSource == MassSource.DERIVED
    val examMassLabel = buildString {
        append(PeriodicQuizEngine.fmtMass(element.atomicMass))
        when (element.massSource) {
            MassSource.DERIVED -> append(" (unverified †)")
            MassSource.SCHOOL -> append(" (HSC school)")
            MassSource.USER -> Unit
        }
    }
    val preciseMassLabel = PeriodicQuizEngine.fmtMass(element.atomicMassPrecise) +
        if (isDerived) " †" else ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        contentColor = colors.textMain
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(badgeBg)
                            .border(1.dp, badgeFg.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = element.atomicNumber.toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg.copy(alpha = 0.85f)
                            )
                            Text(
                                text = element.symbol,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                color = badgeFg
                            )
                        }
                    }

                    Column {
                        Text(
                            text = element.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textMain
                        )
                        Text(
                            text = element.category.label,
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        if (element.alternateNames.isNotEmpty()) {
                            Text(
                                text = "Also: ${element.alternateNames.joinToString(", ")}",
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
            }

            // Mastery summary if seen
            if (mastery != null && mastery.seen > 0) {
                val pct = ((mastery.correct.toDouble() / mastery.seen.toDouble()) * 100.0).toInt()
                val minBox = PeriodicQuizEngine.minBox(mastery)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accuracy: ${mastery.correct}/${mastery.seen} ($pct%)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMain
                    )
                    Text(
                        text = "Leitner Box $minBox",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (minBox == 1) colors.incorrect else colors.correct
                    )
                }
            }

            // 2-column KV grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailKvBox("ATOMIC NUMBER (Z)", element.atomicNumber.toString(), Modifier.weight(1f))
                    DetailKvBox("PERIOD", element.period.toString(), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailKvBox("GROUP (IUPAC / CLASSIC)", groupStr, Modifier.weight(1f))
                    DetailKvBox("BLOCK", blockNote, Modifier.weight(1f))
                }
                when (prefs.massDisplay) {
                    PeriodicMassDisplay.EXAM -> {
                        DetailKvBox(
                            label = "EXAM ATOMIC MASS",
                            value = examMassLabel,
                            modifier = Modifier.fillMaxWidth(),
                            sub = if (element.massIsApprox) "* Longest-lived isotope" else null
                        )
                    }
                    PeriodicMassDisplay.PRECISE -> {
                        DetailKvBox(
                            label = "PRECISE (IUPAC)",
                            value = preciseMassLabel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PeriodicMassDisplay.BOTH -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DetailKvBox(
                                label = "EXAM ATOMIC MASS",
                                value = examMassLabel,
                                modifier = Modifier.weight(1f),
                                sub = if (element.massIsApprox) "* Longest-lived isotope" else null
                            )
                            DetailKvBox(
                                label = "PRECISE (IUPAC)",
                                value = preciseMassLabel,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Exam tags
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "EXAM TAGS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    color = colors.textSecondary
                )
                if (element.examTags.isEmpty()) {
                    Text(text = "None", fontSize = 12.sp, color = colors.textSecondary)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        element.examTags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.cardBorder, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = PeriodicTableData.tagLabels[tag] ?: tag,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMain
                                )
                            }
                        }
                    }
                }
            }

            if (isDerived) {
                Text(
                    text = "† Unverified derived mass — double-check with your NCTB textbook table.",
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun DetailKvBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null
) {
    val colors = ZenTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                color = colors.textSecondary
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = colors.textMain
            )
            if (sub != null) {
                Text(
                    text = sub,
                    fontSize = 10.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
