package com.example.domain

import com.example.data.ElementCategory
import com.example.data.PeriodicElement
import com.example.data.PeriodicTableData
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

enum class PeriodicPracticeMode(val key: String, val label: String) {
    MCQ("mcq", "MCQ"),
    POSITION("position", "Position"),
    TYPING("typing", "Typing");

    companion object {
        fun fromKey(key: String): PeriodicPracticeMode = entries.find { it.key == key } ?: MCQ
    }
}

enum class PeriodicQuestionType(val key: String, val supportsTyping: Boolean) {
    SYMBOL_NAME("symbol-name", true),
    NAME_SYMBOL("name-symbol", true),
    NUMBER_SYMBOL("number-symbol", true),
    SYMBOL_NUMBER("symbol-number", true),
    NUMBER_NAME("number-name", false),
    SYMBOL_PERIOD("symbol-period", false),
    SYMBOL_GROUP("symbol-group", false),
    SYMBOL_MASS("symbol-mass", true),
    MASS_SYMBOL("mass-symbol", false),
    CELL_ELEMENT("cell-element", false),
    ELEMENT_POSITION("element-position", false);

    companion object {
        fun fromKey(key: String): PeriodicQuestionType? = entries.find { it.key == key }
    }
}

enum class PeriodicTopic(
    val key: String,
    val label: String,
    val types: List<PeriodicQuestionType>
) {
    NAMES("names", "Symbol ↔ Name", listOf(PeriodicQuestionType.SYMBOL_NAME, PeriodicQuestionType.NAME_SYMBOL)),
    NUMBERS("numbers", "Number ↔ Symbol", listOf(PeriodicQuestionType.NUMBER_SYMBOL, PeriodicQuestionType.SYMBOL_NUMBER, PeriodicQuestionType.NUMBER_NAME)),
    POSITION("position", "Position (P/G)", listOf(PeriodicQuestionType.SYMBOL_PERIOD, PeriodicQuestionType.SYMBOL_GROUP, PeriodicQuestionType.ELEMENT_POSITION)),
    MASS("mass", "Atomic Mass", listOf(PeriodicQuestionType.SYMBOL_MASS, PeriodicQuestionType.MASS_SYMBOL)),
    CELL("cell", "Grid Cell → Element", listOf(PeriodicQuestionType.CELL_ELEMENT));

    companion object {
        fun fromKey(key: String): PeriodicTopic? = entries.find { it.key == key }
    }
}

enum class PeriodicDeckFilter(val key: String, val label: String) {
    ALL("all", "All 59"),
    WEAK("weak", "Weak (Box 1)"),
    TAG("tag", "By Tag");

    companion object {
        fun fromKey(key: String): PeriodicDeckFilter = entries.find { it.key == key } ?: ALL
    }
}

enum class PeriodicQuestionKind(val key: String) {
    MCQ("mcq"),
    POSITION("position"),
    TYPING("typing")
}

enum class PeriodicTypingInput {
    TEXT,
    NUMERIC,
    DECIMAL
}

sealed class PeriodicGroupAnswer {
    data class Iupac(val group: Int) : PeriodicGroupAnswer()
    data object Lanthanoid : PeriodicGroupAnswer()
    data object Actinoid : PeriodicGroupAnswer()
}

data class PeriodicCellTarget(val row: Int, val col: Int)

data class PeriodicQuestion(
    val id: String,
    val type: PeriodicQuestionType,
    val kind: PeriodicQuestionKind,
    val element: PeriodicElement,
    val prompt: String,
    val ask: String,
    val sub: String = "",
    val cell: PeriodicCellTarget? = null,
    val options: List<String> = emptyList(),
    val correctIndex: Int = -1,
    val expectedPeriod: Int? = null,
    val expectedGroup: PeriodicGroupAnswer? = null,
    val positionAnswerText: String = "",
    val typingInputType: PeriodicTypingInput = PeriodicTypingInput.TEXT,
    val explain: String
)

data class ElementMastery(
    val seen: Int = 0,
    val correct: Int = 0,
    val boxes: Map<String, Int> = emptyMap()
)

data class WeakElementRow(
    val element: PeriodicElement,
    val seen: Int,
    val accuracy: Double,
    val minBox: Int
)

data class TypedCheckResult(
    val correct: Boolean,
    val canonical: String
)

data class PositionCheckResult(
    val correct: Boolean,
    val periodOk: Boolean,
    val groupOk: Boolean
)

data class PickResult(
    val element: PeriodicElement,
    val type: PeriodicQuestionType,
    val resetUsed: Boolean
)

/**
 * Pure-Kotlin quiz engine ported 1:1 from PeriodicPractice/js/quiz.js.
 */
object PeriodicQuizEngine {
    const val LAN = "Lanthanoid series"
    const val ACT = "Actinoid series"
    const val MASS_GAP = 0.3

    private val BOX_WEIGHT = mapOf(1 to 3, 2 to 2, 3 to 1)

    private val LOOKALIKES: List<List<String>> = listOf(
        listOf("Co", "Cu", "Cr", "Cs", "Ca", "Cd", "C", "Cl"),
        listOf("Sn", "Sb", "Si", "S", "Se", "Sc", "Sr"),
        listOf("Pt", "Pd", "Pb", "P"),
        listOf("Ag", "Au", "As", "Al", "Ar", "Ac"),
        listOf("Na", "Ne", "Ni", "N"),
        listOf("Mg", "Mn", "Mo"),
        listOf("Ti", "Te", "Th"),
        listOf("B", "Be", "Ba", "Bi", "Br"),
        listOf("K", "Kr"),
        listOf("Ga", "Ge"),
        listOf("Rb", "Rn"),
        listOf("Hg", "H", "He"),
        listOf("F", "Fe"),
        listOf("I", "U"),
        listOf("Li", "La"),
        listOf("Zn", "Sn", "Se"),
        listOf("Xe", "Kr", "Ar", "Ne")
    )

    private val LOOK_MAP: Map<String, Set<String>> = buildMap {
        val temp = mutableMapOf<String, MutableSet<String>>()
        for (group in LOOKALIKES) {
            for (sym in group) {
                val set = temp.getOrPut(sym) { mutableSetOf() }
                for (other in group) {
                    if (other != sym) set.add(other)
                }
            }
        }
        temp.forEach { (k, v) -> put(k, v.toSet()) }
    }

    private var seq = 0

    fun fmtMass(m: Double): String {
        val asLong = m.toLong()
        if (m == asLong.toDouble()) return asLong.toString()
        return BigDecimal.valueOf(m).stripTrailingZeros().toPlainString()
    }

    private fun decimals(m: Double): Int {
        val s = fmtMass(m)
        val idx = s.indexOf('.')
        return if (idx < 0) 0 else s.length - idx - 1
    }

    fun seriesOf(el: PeriodicElement): String =
        if (el.category == ElementCategory.LANTHANOID) LAN else ACT

    fun groupText(g: Int, showClassical: Boolean): String {
        val cls = PeriodicTableData.classicalGroups.getOrNull(g)
        return if (showClassical && cls != null) "Group $g ($cls)" else "Group $g"
    }

    fun groupLabel(el: PeriodicElement, showClassical: Boolean): String {
        val g = el.iupacGroup ?: return seriesOf(el)
        return groupText(g, showClassical)
    }

    fun posText(period: Int, groupLbl: String): String = "Period $period, $groupLbl"

    fun explain(el: PeriodicElement): String {
        val pos = if (el.isFSeries) {
            "period ${el.period}, ${seriesOf(el)}"
        } else {
            "period ${el.period}, group ${el.iupacGroup} (${el.classicalGroup})"
        }
        return "${el.symbol} (${el.name}), Z = ${el.atomicNumber}, is in $pos; ${el.category.label.lowercase()}; exam mass ${fmtMass(el.atomicMass)}."
    }

    private fun <T> shuffle(list: List<T>, rng: Random): List<T> {
        val arr = list.toMutableList()
        for (i in arr.size - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = arr[i]
            arr[i] = arr[j]
            arr[j] = tmp
        }
        return arr
    }

    private fun <T> sortByDouble(list: List<T>, key: (T) -> Double): List<T> =
        list.map { key(it) to it }.sortedBy { it.first }.map { it.second }

    private fun takeDistinct(correct: String, cands: List<String>, k: Int): List<String> {
        val seen = HashSet<String>().apply { add(correct) }
        val out = ArrayList<String>(k)
        for (c in cands) {
            if (out.size >= k) break
            if (seen.add(c)) out.add(c)
        }
        return out
    }

    private fun finalizeOptions(correct: String, distractors: List<String>, rng: Random): Pair<List<String>, Int> {
        val combined = shuffle(listOf(correct) + distractors, rng)
        return combined to combined.indexOf(correct)
    }

    private fun poolFor(el: PeriodicElement, deck: List<PeriodicElement>, k: Int): List<PeriodicElement> {
        val inDeck = deck.filter { it.symbol != el.symbol }
        return if (inDeck.size >= k * 2) inDeck else PeriodicTableData.elements.filter { it.symbol != el.symbol }
    }

    private fun similar(el: PeriodicElement, pool: List<PeriodicElement>, k: Int, rng: Random): List<PeriodicElement> {
        val look = LOOK_MAP[el.symbol].orEmpty()
        fun isLook(e: PeriodicElement): Boolean = look.contains(e.symbol) || e.symbol.firstOrNull() == el.symbol.firstOrNull()
        fun isNear(e: PeriodicElement): Boolean =
            (!e.isFSeries && !el.isFSeries && e.iupacGroup == el.iupacGroup) ||
                (e.period == el.period && abs(e.atomicNumber - el.atomicNumber) <= 3)

        val looks = shuffle(pool.filter(::isLook), rng)
        val nears = shuffle(pool.filter { isNear(it) && !isLook(it) }, rng)
        val n = ceil(k / 2.0).toInt()
        return looks.take(n) + nears + looks.drop(n) + shuffle(pool, rng) +
            shuffle(PeriodicTableData.elements.filter { it.symbol != el.symbol }, rng)
    }

    private fun elOptions(
        el: PeriodicElement,
        deck: List<PeriodicElement>,
        k: Int,
        rng: Random,
        fn: (PeriodicElement) -> String
    ): Pair<List<String>, Int> {
        val correct = fn(el)
        val cands = similar(el, poolFor(el, deck, k), k, rng).map(fn)
        return finalizeOptions(correct, takeDistinct(correct, cands, k), rng)
    }

    private fun numOptions(el: PeriodicElement, k: Int, rng: Random): Pair<List<String>, Int> {
        val z = el.atomicNumber
        val deltas = listOf(1, 2, 3, 4, 5, 6, -1, -2, -3, -4, -5, -6)
        val cands = sortByDouble(deltas) { d -> abs(d) + rng.nextDouble() * 3.0 }
            .map { d -> z + d }
            .filter { it in 1..118 }
            .map { it.toString() }
        val correct = z.toString()
        return finalizeOptions(correct, takeDistinct(correct, cands, k), rng)
    }

    private fun periodOptions(el: PeriodicElement, k: Int, rng: Random): Pair<List<String>, Int> {
        val ans = "Period ${el.period}"
        val ps = sortByDouble((1..7).filter { it != el.period }) { p ->
            abs(p - el.period) + rng.nextDouble() * 1.5
        }.map { "Period $it" }
        return finalizeOptions(ans, takeDistinct(ans, ps, k), rng)
    }

    private fun groupOptions(el: PeriodicElement, k: Int, showClassical: Boolean, rng: Random): Pair<List<String>, Int> {
        if (el.isFSeries) {
            val ans = seriesOf(el)
            val other = if (ans == LAN) ACT else LAN
            val gs = sortByDouble(listOf(2, 3, 4, 5, 6, 7)) { g ->
                abs(g - 3) + rng.nextDouble() * 2.0
            }.map { groupText(it, showClassical) }
            return finalizeOptions(ans, takeDistinct(ans, listOf(other) + gs, k), rng)
        }
        val g = el.iupacGroup!!
        val ans = groupText(g, showClassical)
        val gs = (1..18).filter { it != g }
        val sorted = sortByDouble(gs) { x -> abs(x - g) + rng.nextDouble() * 2.5 }
            .map { groupText(it, showClassical) }
        return finalizeOptions(ans, takeDistinct(ans, sorted, k), rng)
    }

    private fun posOptions(el: PeriodicElement, k: Int, showClassical: Boolean, rng: Random): Pair<List<String>, Int> {
        val p = el.period
        if (el.isFSeries) {
            val s = seriesOf(el)
            val o = if (s == LAN) ACT else LAN
            val alt = if (p == 6) 7 else 6
            val g3 = groupText(3, showClassical)
            val g4 = groupText(4, showClassical)
            val firstBatch = shuffle(listOf(p to o, alt to s, p to g3, alt to o), rng)
            val secondBatch = shuffle(listOf(p to g4, alt to g3, (p - 1) to s, alt to g4), rng)
            val cands = (firstBatch + secondBatch).map { (pp, lbl) -> posText(pp, lbl) }
            val ans = posText(p, s)
            return finalizeOptions(ans, takeDistinct(ans, cands, k), rng)
        }
        val g = el.iupacGroup!!
        val ans = posText(p, groupText(g, showClassical))
        data class PosCand(val pp: Int, val gg: Int, val score: Double)
        val raw = mutableListOf<PosCand>()
        for (dp in -2..2) {
            for (dg in -3..3) {
                val pp = p + dp
                val gg = g + dg
                if ((dp != 0 || dg != 0) && pp in 1..7 && gg in 1..18) {
                    raw.add(PosCand(pp, gg, abs(dp) + abs(dg) + rng.nextDouble() * 1.5))
                }
            }
        }
        val cands = sortByDouble(raw) { it.score }.map { posText(it.pp, groupText(it.gg, showClassical)) }
        return finalizeOptions(ans, takeDistinct(ans, cands, k), rng)
    }

    private fun massOptions(el: PeriodicElement, k: Int, rng: Random): Pair<List<String>, Int> {
        val m = el.atomicMass
        val dec = decimals(m)
        val base = when {
            dec == 0 -> 1.0
            dec == 1 && fmtMass(m).endsWith(".5") -> 0.5
            else -> 0.3
        }
        val neigh = sortByDouble(
            PeriodicTableData.elements.filter { it.symbol != el.symbol && abs(it.atomicMass - m) <= m * 0.15 }
        ) { e -> abs(e.atomicMass - m) / m + rng.nextDouble() * 0.04 }
            .map { it.atomicMass }

        val steps = mutableListOf<Double>()
        for (n in 1..10) {
            val sign = if (rng.nextDouble() < 0.5) 1 else -1
            val v1 = BigDecimal.valueOf(m + sign * base * n).setScale(dec, RoundingMode.HALF_UP).toDouble()
            val v2 = BigDecimal.valueOf(m - sign * base * n).setScale(dec, RoundingMode.HALF_UP).toDouble()
            steps.add(v1)
            steps.add(v2)
        }
        val half = ceil(k / 2.0).toInt()
        val combined = neigh.take(half) + steps.take(4) + neigh.drop(half) + steps.drop(4)
        val filtered = combined
            .filter { v ->
                v > 0.0 &&
                    abs(v - m) >= MASS_GAP - 1e-9 &&
                    abs(v - el.atomicMassPrecise) >= MASS_GAP - 1e-9
            }
            .map(::fmtMass)
        val correct = fmtMass(m)
        return finalizeOptions(correct, takeDistinct(correct, filtered, k), rng)
    }

    private fun massSymOptions(el: PeriodicElement, deck: List<PeriodicElement>, k: Int, rng: Random): Pair<List<String>, Int> {
        val m = el.atomicMass
        fun diff(e: PeriodicElement) = abs(e.atomicMass - m) > 1e-9
        val sorted = sortByDouble(poolFor(el, deck, k).filter(::diff)) { e ->
            abs(e.atomicMass - m) / m + rng.nextDouble() * 0.05
        }
        val cands = (sorted.take((k - 1).coerceAtLeast(0)) +
            shuffle(sorted.drop((k - 1).coerceAtLeast(0)), rng) +
            shuffle(PeriodicTableData.elements.filter { it.symbol != el.symbol && diff(it) }, rng))
            .map { it.symbol }
        return finalizeOptions(el.symbol, takeDistinct(el.symbol, cands, k), rng)
    }

    private fun cellOptions(el: PeriodicElement, deck: List<PeriodicElement>, k: Int, rng: Random): Pair<List<String>, Int> {
        val pool = poolFor(el, deck, k)
        val close = shuffle(
            pool.filter { abs(it.gridRow - el.gridRow) + abs(it.gridCol - el.gridCol) <= 2 },
            rng
        )
        val cands = (close.take(ceil(k / 2.0).toInt()) + similar(el, pool, k, rng)).map { it.symbol }
        return finalizeOptions(el.symbol, takeDistinct(el.symbol, cands, k), rng)
    }

    fun makeMcqQuestion(
        type: PeriodicQuestionType,
        element: PeriodicElement? = null,
        deck: List<PeriodicElement> = PeriodicTableData.elements,
        optionCount: Int = 4,
        showClassical: Boolean = false,
        rng: Random = Random.Default
    ): PeriodicQuestion {
        val activeDeck = if (deck.isNotEmpty()) deck else PeriodicTableData.elements
        val el = element ?: activeDeck[rng.nextInt(activeDeck.size)]
        val k = (if (optionCount == 6) 6 else 4) - 1

        var prompt = el.symbol
        var sub = ""
        var ask = ""
        var cell: PeriodicCellTarget? = null
        val optsPair: Pair<List<String>, Int> = when (type) {
            PeriodicQuestionType.SYMBOL_NAME -> {
                prompt = el.symbol
                ask = "Which element has this symbol?"
                elOptions(el, activeDeck, k, rng) { it.name }
            }
            PeriodicQuestionType.NAME_SYMBOL -> {
                prompt = el.name
                ask = "What is the symbol?"
                elOptions(el, activeDeck, k, rng) { it.symbol }
            }
            PeriodicQuestionType.NUMBER_SYMBOL -> {
                prompt = el.atomicNumber.toString()
                ask = "Which element has this atomic number?"
                elOptions(el, activeDeck, k, rng) { it.symbol }
            }
            PeriodicQuestionType.NUMBER_NAME -> {
                prompt = el.atomicNumber.toString()
                ask = "Name the element with this atomic number"
                elOptions(el, activeDeck, k, rng) { it.name }
            }
            PeriodicQuestionType.SYMBOL_NUMBER -> {
                prompt = el.symbol
                sub = el.name
                ask = "What is its atomic number?"
                numOptions(el, k, rng)
            }
            PeriodicQuestionType.SYMBOL_PERIOD -> {
                prompt = el.symbol
                sub = el.name
                ask = "Which period?"
                periodOptions(el, k, rng)
            }
            PeriodicQuestionType.SYMBOL_GROUP -> {
                prompt = el.symbol
                sub = el.name
                ask = "Which group?"
                groupOptions(el, k, showClassical, rng)
            }
            PeriodicQuestionType.SYMBOL_MASS -> {
                prompt = el.symbol
                sub = el.name
                ask = "Exam atomic mass?"
                massOptions(el, k, rng)
            }
            PeriodicQuestionType.MASS_SYMBOL -> {
                prompt = fmtMass(el.atomicMass)
                ask = "Which element has this exam atomic mass?"
                massSymOptions(el, activeDeck, k, rng)
            }
            PeriodicQuestionType.CELL_ELEMENT -> {
                prompt = ""
                ask = "Which element is in the highlighted cell?"
                cell = PeriodicCellTarget(el.gridRow, el.gridCol)
                cellOptions(el, activeDeck, k, rng)
            }
            PeriodicQuestionType.ELEMENT_POSITION -> {
                prompt = el.symbol
                sub = el.name
                ask = "Where is it in the table?"
                posOptions(el, k, showClassical, rng)
            }
        }

        return PeriodicQuestion(
            id = "${type.key}:${el.symbol}:${++seq}",
            type = type,
            kind = PeriodicQuestionKind.MCQ,
            element = el,
            prompt = prompt,
            ask = ask,
            sub = sub,
            cell = cell,
            options = optsPair.first,
            correctIndex = optsPair.second,
            explain = explain(el)
        )
    }

    private data class TypingSpec(
        val prompt: String,
        val ask: String,
        val sub: String,
        val inputType: PeriodicTypingInput
    )

    fun makeTypingQuestion(
        type: PeriodicQuestionType,
        element: PeriodicElement? = null,
        deck: List<PeriodicElement> = PeriodicTableData.elements,
        rng: Random = Random.Default
    ): PeriodicQuestion {
        val activeDeck = if (deck.isNotEmpty()) deck else PeriodicTableData.elements
        val el = element ?: activeDeck[rng.nextInt(activeDeck.size)]
        val spec = when (type) {
            PeriodicQuestionType.SYMBOL_NAME -> TypingSpec(el.symbol, "Type the element name", "", PeriodicTypingInput.TEXT)
            PeriodicQuestionType.NAME_SYMBOL -> TypingSpec(el.name, "Type the symbol", "", PeriodicTypingInput.TEXT)
            PeriodicQuestionType.NUMBER_SYMBOL -> TypingSpec(el.atomicNumber.toString(), "Type the symbol for this atomic number", "", PeriodicTypingInput.TEXT)
            PeriodicQuestionType.SYMBOL_NUMBER -> TypingSpec(el.symbol, "Type the atomic number", el.name, PeriodicTypingInput.NUMERIC)
            PeriodicQuestionType.SYMBOL_MASS -> TypingSpec(el.symbol, "Type the exam atomic mass", el.name, PeriodicTypingInput.DECIMAL)
            else -> throw IllegalArgumentException("Not a typing question type: ${type.key}")
        }

        return PeriodicQuestion(
            id = "t:${type.key}:${el.symbol}:${++seq}",
            type = type,
            kind = PeriodicQuestionKind.TYPING,
            element = el,
            prompt = spec.prompt,
            ask = spec.ask,
            sub = spec.sub,
            typingInputType = spec.inputType,
            explain = explain(el)
        )
    }

    fun makePositionQuestion(
        element: PeriodicElement? = null,
        deck: List<PeriodicElement> = PeriodicTableData.elements,
        rng: Random = Random.Default
    ): PeriodicQuestion {
        val activeDeck = if (deck.isNotEmpty()) deck else PeriodicTableData.elements
        val el = element ?: activeDeck[rng.nextInt(activeDeck.size)]
        val expectedGroup = when {
            el.isFSeries && el.category == ElementCategory.LANTHANOID -> PeriodicGroupAnswer.Lanthanoid
            el.isFSeries -> PeriodicGroupAnswer.Actinoid
            else -> PeriodicGroupAnswer.Iupac(el.iupacGroup!!)
        }
        return PeriodicQuestion(
            id = "p:${el.symbol}:${++seq}",
            type = PeriodicQuestionType.ELEMENT_POSITION,
            kind = PeriodicQuestionKind.POSITION,
            element = el,
            prompt = el.symbol,
            ask = "Pick its period and group",
            sub = el.name,
            expectedPeriod = el.period,
            expectedGroup = expectedGroup,
            positionAnswerText = posText(el.period, groupLabel(el, false)),
            explain = explain(el)
        )
    }

    fun checkTyped(type: PeriodicQuestionType, el: PeriodicElement, input: String?): TypedCheckResult {
        val raw = (input ?: "").trim()
        val s = raw.lowercase()
        return when (type) {
            PeriodicQuestionType.SYMBOL_NAME, PeriodicQuestionType.NUMBER_NAME -> {
                val accepted = listOf(el.name) + el.alternateNames
                TypedCheckResult(
                    correct = s.isNotEmpty() && accepted.any { it.lowercase() == s },
                    canonical = el.name
                )
            }
            PeriodicQuestionType.NAME_SYMBOL, PeriodicQuestionType.NUMBER_SYMBOL -> {
                TypedCheckResult(
                    correct = s == el.symbol.lowercase(),
                    canonical = el.symbol
                )
            }
            PeriodicQuestionType.SYMBOL_NUMBER -> {
                val valid = Regex("^\\d+$").matches(raw) && raw.toIntOrNull() == el.atomicNumber
                TypedCheckResult(correct = valid, canonical = el.atomicNumber.toString())
            }
            PeriodicQuestionType.SYMBOL_MASS -> {
                val parsed = if (Regex("^\\d+([.,]\\d+)?$").matches(raw)) {
                    raw.replace(',', '.').toDoubleOrNull()
                } else {
                    null
                }
                val ok = parsed != null && parsed.isFinite() && (
                    abs(parsed - el.atomicMass) < 1e-9 ||
                        abs(parsed - el.atomicMassPrecise) <= 0.15 + 1e-9
                    )
                TypedCheckResult(correct = ok, canonical = fmtMass(el.atomicMass))
            }
            else -> throw IllegalArgumentException("Not a typing question type: ${type.key}")
        }
    }

    fun checkPosition(el: PeriodicElement, period: Int?, group: PeriodicGroupAnswer?): PositionCheckResult {
        val wantGroup: PeriodicGroupAnswer = when {
            el.isFSeries && el.category == ElementCategory.LANTHANOID -> PeriodicGroupAnswer.Lanthanoid
            el.isFSeries -> PeriodicGroupAnswer.Actinoid
            else -> PeriodicGroupAnswer.Iupac(el.iupacGroup!!)
        }
        val periodOk = period == el.period
        val groupOk = group == wantGroup
        return PositionCheckResult(
            correct = periodOk && groupOk,
            periodOk = periodOk,
            groupOk = groupOk
        )
    }

    fun minBox(mastery: ElementMastery?): Int {
        val values = mastery?.boxes?.values
        return if (values.isNullOrEmpty()) 1 else values.min()
    }

    fun isWeak(mastery: ElementMastery?): Boolean =
        mastery != null && mastery.seen > 0 && minBox(mastery) == 1

    fun weakList(stats: Map<String, ElementMastery>, limit: Int = Int.MAX_VALUE): List<WeakElementRow> {
        val rows = PeriodicTableData.elements.mapNotNull { el ->
            val s = stats[el.symbol]
            if (!isWeak(s)) null
            else {
                val acc = if (s!!.seen > 0) s.correct.toDouble() / s.seen.toDouble() else 0.0
                WeakElementRow(element = el, seen = s.seen, accuracy = acc, minBox = minBox(s))
            }
        }
        return rows.sortedBy { it.minBox * 10.0 + it.accuracy }.take(limit)
    }

    fun buildDeck(
        filter: PeriodicDeckFilter = PeriodicDeckFilter.ALL,
        tag: String = "aufbau-exception",
        customSymbols: List<String>? = null,
        stats: Map<String, ElementMastery> = emptyMap()
    ): List<PeriodicElement> {
        if (!customSymbols.isNullOrEmpty()) {
            val set = customSymbols.toSet()
            return PeriodicTableData.elements.filter { it.symbol in set }
        }
        return when (filter) {
            PeriodicDeckFilter.WEAK -> PeriodicTableData.elements.filter { isWeak(stats[it.symbol]) }
            PeriodicDeckFilter.TAG -> PeriodicTableData.elements.filter { tag in it.examTags }
            PeriodicDeckFilter.ALL -> PeriodicTableData.elements
        }
    }

    fun typesForSession(mode: PeriodicPracticeMode, topics: Set<PeriodicTopic>): List<PeriodicQuestionType> {
        if (mode == PeriodicPracticeMode.POSITION) {
            return listOf(PeriodicQuestionType.ELEMENT_POSITION, PeriodicQuestionType.CELL_ELEMENT)
        }
        val out = buildList {
            for (topic in PeriodicTopic.entries) {
                if (topic in topics) {
                    for (t in topic.types) {
                        if (mode == PeriodicPracticeMode.TYPING && !t.supportsTyping) continue
                        add(t)
                    }
                }
            }
        }
        return out.ifEmpty {
            if (mode == PeriodicPracticeMode.TYPING) {
                listOf(PeriodicQuestionType.SYMBOL_NAME)
            } else {
                listOf(PeriodicQuestionType.SYMBOL_NAME, PeriodicQuestionType.NAME_SYMBOL)
            }
        }
    }

    fun pickNext(
        deck: List<PeriodicElement>,
        types: List<PeriodicQuestionType>,
        stats: Map<String, ElementMastery> = emptyMap(),
        recent: List<String> = emptyList(),
        used: List<String> = emptyList(),
        rng: Random = Random.Default
    ): PickResult {
        val type = types[rng.nextInt(types.size)]
        var resetUsed = false
        var cands = deck.filter { it.symbol !in used && it.symbol !in recent }
        if (cands.isEmpty()) {
            resetUsed = true
            cands = deck.filter { it.symbol !in recent }
        }
        if (cands.isEmpty()) {
            val lastRecent = recent.lastOrNull()
            cands = deck.filter { it.symbol != lastRecent }
        }
        if (cands.isEmpty()) {
            cands = deck
        }
        val weights = cands.map { el ->
            val box = stats[el.symbol]?.boxes?.get(type.key) ?: 1
            BOX_WEIGHT[box] ?: 3
        }
        val totalW = weights.sum().toDouble()
        var x = rng.nextDouble() * totalW
        var i = 0
        while (i < cands.size - 1 && x >= weights[i]) {
            x -= weights[i]
            i++
        }
        return PickResult(element = cands[i], type = type, resetUsed = resetUsed)
    }
}
