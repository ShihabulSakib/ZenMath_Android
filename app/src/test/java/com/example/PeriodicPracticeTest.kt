package com.example

import com.example.data.ConstantsLoader
import com.example.data.MassSource
import com.example.data.PeriodicImportResult
import com.example.data.PeriodicProgressCodec
import com.example.data.PeriodicProgressData
import com.example.data.PeriodicTableData
import com.example.domain.PeriodicGroupAnswer
import com.example.domain.PeriodicQuestionType
import com.example.domain.PeriodicQuizEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PeriodicPracticeTest {

    private val userMasses = mapOf(
        "H" to 1.0, "C" to 12.0, "N" to 14.0, "O" to 16.0, "Na" to 23.0, "Mg" to 24.0, "Al" to 27.0,
        "P" to 31.0, "S" to 32.0, "Cl" to 35.5, "K" to 39.1, "Ca" to 40.0, "Cr" to 52.0,
        "Mn" to 54.93, "Fe" to 55.85, "Co" to 59.0, "Ni" to 58.7, "Cu" to 63.5, "Zn" to 65.4,
        "As" to 74.9, "Br" to 80.0, "Ag" to 108.0, "I" to 127.0, "Ba" to 137.0,
        "Au" to 197.0, "Hg" to 200.5, "Pb" to 207.0
    )

    private val schoolMasses = mapOf(
        "He" to 4.0, "Li" to 7.0, "Be" to 9.0, "B" to 11.0, "F" to 19.0, "Ne" to 20.0,
        "Si" to 28.0, "Ar" to 40.0, "Se" to 79.0, "Sn" to 119.0, "Pt" to 195.0, "U" to 238.0
    )

    @Test
    fun `59 essential elements with unique Z and 118 unique grid cells`() {
        val elements = PeriodicTableData.elements
        val other = PeriodicTableData.otherCells
        assertEquals(59, elements.size)
        assertEquals(59, elements.map { it.atomicNumber }.toSet().size)

        val cells = elements.map { "${it.gridRow}:${it.gridCol}" } + other.map { "${it.gridRow}:${it.gridCol}" }
        assertEquals(118, cells.size)
        assertEquals(118, cells.toSet().size)
        assertFalse(cells.any { it.startsWith("${PeriodicTableData.SPACER_ROW}:") })

        val allZ = elements.map { it.atomicNumber }.toSet() + other.map { it.atomicNumber }.toSet()
        assertEquals((1..118).toSet(), allZ)
    }

    @Test
    fun `27 user, 12 school, and 20 derived masses match PeriodicPractice truth`() {
        val users = PeriodicTableData.elements.filter { it.massSource == MassSource.USER }
        assertEquals(27, users.size)
        for (el in users) {
            assertEquals("User mass mismatch for ${el.symbol}", userMasses[el.symbol]!!, el.atomicMass, 1e-9)
        }

        val schools = PeriodicTableData.elements.filter { it.massSource == MassSource.SCHOOL }
        assertEquals(12, schools.size)
        for (el in schools) {
            assertEquals("School mass mismatch for ${el.symbol}", schoolMasses[el.symbol]!!, el.atomicMass, 1e-9)
        }

        val derived = PeriodicTableData.elements.filter { it.massSource == MassSource.DERIVED }
        assertEquals(20, derived.size)
    }

    @Test
    fun `ZenMath constants JSON atomic masses updated to PWA exam values`() {
        val dataset = ConstantsLoader.getDataset(failLoudly = true)
        assertEquals(39, dataset.atomicMasses.size)
        val bySym = dataset.atomicMasses.associateBy { it.symbol }
        val expectedUpdated = mapOf(
            "K" to 39.1,
            "Mn" to 54.93,
            "Fe" to 55.85,
            "Ni" to 58.7,
            "Zn" to 65.4,
            "As" to 74.9,
            "Hg" to 200.5
        )
        for ((sym, expected) in expectedUpdated) {
            val entry = bySym[sym]
            assertNotNull("Missing $sym in constants JSON", entry)
            assertEquals("Mismatch for $sym", expected, entry!!.relativeAtomicMassSchool, 1e-9)
        }
        for (entry in dataset.atomicMasses) {
            val pwa = PeriodicTableData.bySymbol[entry.symbol]
            assertNotNull("Missing ${entry.symbol} in PeriodicTableData", pwa)
            assertEquals("JSON vs PWA mismatch for ${entry.symbol}", pwa!!.atomicMass, entry.relativeAtomicMassSchool, 1e-9)
        }
    }

    @Test
    fun `groupLabel handles main-group, classical, and f-series`() {
        val cu = PeriodicTableData.bySymbol.getValue("Cu")
        val la = PeriodicTableData.bySymbol.getValue("La")
        val th = PeriodicTableData.bySymbol.getValue("Th")

        assertEquals("Group 11", PeriodicQuizEngine.groupLabel(cu, showClassical = false))
        assertEquals("Group 11 (IB)", PeriodicQuizEngine.groupLabel(cu, showClassical = true))
        assertEquals(PeriodicQuizEngine.LAN, PeriodicQuizEngine.groupLabel(la, showClassical = false))
        assertEquals(PeriodicQuizEngine.ACT, PeriodicQuizEngine.groupLabel(th, showClassical = false))
    }

    private fun expectedTruth(type: PeriodicQuestionType, symbol: String, showClassical: Boolean): String {
        val el = PeriodicTableData.bySymbol.getValue(symbol)
        return when (type) {
            PeriodicQuestionType.SYMBOL_NAME -> el.name
            PeriodicQuestionType.NAME_SYMBOL -> el.symbol
            PeriodicQuestionType.NUMBER_SYMBOL -> el.symbol
            PeriodicQuestionType.NUMBER_NAME -> el.name
            PeriodicQuestionType.SYMBOL_NUMBER -> el.atomicNumber.toString()
            PeriodicQuestionType.SYMBOL_PERIOD -> "Period ${el.period}"
            PeriodicQuestionType.SYMBOL_GROUP -> PeriodicQuizEngine.groupLabel(el, showClassical)
            PeriodicQuestionType.SYMBOL_MASS -> PeriodicQuizEngine.fmtMass(el.atomicMass)
            PeriodicQuestionType.MASS_SYMBOL -> el.symbol
            PeriodicQuestionType.CELL_ELEMENT -> el.symbol
            PeriodicQuestionType.ELEMENT_POSITION -> "Period ${el.period}, ${PeriodicQuizEngine.groupLabel(el, showClassical)}"
        }
    }

    @Test
    fun `all 11 MCQ question types generate valid 4 and 6 option questions`() {
        val smallDeck = PeriodicTableData.elements.filter { "coinage-metal" in it.examTags }
        for (type in PeriodicQuestionType.entries) {
            for (optCount in listOf(4, 6)) {
                val rng = Random(1000 + optCount)
                repeat(200) { i ->
                    val cls = i % 3 == 0
                    val deck = if (i % 10 == 9) smallDeck else PeriodicTableData.elements
                    val el = deck[rng.nextInt(deck.size)]
                    val q = PeriodicQuizEngine.makeMcqQuestion(
                        type = type,
                        element = el,
                        deck = deck,
                        optionCount = optCount,
                        showClassical = cls,
                        rng = rng
                    )
                    assertEquals(optCount, q.options.size)
                    assertEquals(optCount, q.options.toSet().size)
                    val want = expectedTruth(type, el.symbol, cls)
                    assertTrue(q.correctIndex in q.options.indices)
                    assertEquals(want, q.options[q.correctIndex])
                    assertEquals(1, q.options.count { it == want })

                    if (type == PeriodicQuestionType.SYMBOL_MASS) {
                        q.options.forEachIndexed { idx, opt ->
                            if (idx != q.correctIndex) {
                                val v = opt.toDouble()
                                assertTrue(abs(v - el.atomicMass) >= PeriodicQuizEngine.MASS_GAP - 1e-6)
                                assertTrue(abs(v - el.atomicMassPrecise) >= PeriodicQuizEngine.MASS_GAP - 1e-6)
                            }
                        }
                    }
                    if (type == PeriodicQuestionType.MASS_SYMBOL) {
                        q.options.forEachIndexed { idx, opt ->
                            if (idx != q.correctIndex) {
                                val other = PeriodicTableData.bySymbol.getValue(opt)
                                assertTrue(abs(other.atomicMass - el.atomicMass) > 1e-9)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `mass distractors avoid precise values and twin masses`() {
        val rng = Random(7)
        for ((sym, bad) in listOf("Cl" to "35.45", "Cu" to "63.55", "Zn" to "65.38")) {
            val el = PeriodicTableData.bySymbol.getValue(sym)
            repeat(150) {
                val q = PeriodicQuizEngine.makeMcqQuestion(
                    type = PeriodicQuestionType.SYMBOL_MASS,
                    element = el,
                    optionCount = 6,
                    rng = rng
                )
                assertFalse("$sym offered $bad", bad in q.options)
            }
        }
        val ar = PeriodicTableData.bySymbol.getValue("Ar")
        repeat(150) {
            val q = PeriodicQuizEngine.makeMcqQuestion(
                type = PeriodicQuestionType.MASS_SYMBOL,
                element = ar,
                optionCount = 6,
                rng = rng
            )
            assertFalse("Ar offered Ca (twin mass 40)", "Ca" in q.options)
        }
    }

    @Test
    fun `f-series symbol-group always includes both series`() {
        val rng = Random(42)
        for (sym in listOf("La", "Ac", "Th", "U")) {
            val el = PeriodicTableData.bySymbol.getValue(sym)
            for (optCount in listOf(4, 6)) {
                repeat(50) {
                    val q = PeriodicQuizEngine.makeMcqQuestion(
                        type = PeriodicQuestionType.SYMBOL_GROUP,
                        element = el,
                        optionCount = optCount,
                        rng = rng
                    )
                    assertTrue(PeriodicQuizEngine.LAN in q.options)
                    assertTrue(PeriodicQuizEngine.ACT in q.options)
                    val want = if (sym == "La") PeriodicQuizEngine.LAN else PeriodicQuizEngine.ACT
                    assertEquals(want, q.options[q.correctIndex])
                }
            }
        }
    }

    @Test
    fun `position checking validates period, group, and f-series`() {
        val la = PeriodicTableData.bySymbol.getValue("La")
        val u = PeriodicTableData.bySymbol.getValue("U")
        val cu = PeriodicTableData.bySymbol.getValue("Cu")
        val th = PeriodicTableData.bySymbol.getValue("Th")

        assertTrue(PeriodicQuizEngine.checkPosition(la, 6, PeriodicGroupAnswer.Lanthanoid).correct)
        assertFalse(PeriodicQuizEngine.checkPosition(la, 6, PeriodicGroupAnswer.Iupac(3)).correct)
        assertTrue(PeriodicQuizEngine.checkPosition(u, 7, PeriodicGroupAnswer.Actinoid).correct)

        val cuRes = PeriodicQuizEngine.checkPosition(cu, 4, PeriodicGroupAnswer.Iupac(12))
        assertFalse(cuRes.correct)
        assertTrue(cuRes.periodOk)
        assertFalse(cuRes.groupOk)

        assertEquals("Period 7, Actinoid series", PeriodicQuizEngine.makePositionQuestion(element = th).positionAnswerText)
    }

    @Test
    fun `typing checks alternate names, symbols, atomic numbers, and masses`() {
        fun ok(type: PeriodicQuestionType, sym: String, input: String): Boolean =
            PeriodicQuizEngine.checkTyped(type, PeriodicTableData.bySymbol.getValue(sym), input).correct

        assertTrue(ok(PeriodicQuestionType.SYMBOL_NAME, "S", "sulphur"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_NAME, "S", " Sulfur "))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_NAME, "Al", "Aluminum"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_NAME, "Cs", "cesium"))
        assertTrue(ok(PeriodicQuestionType.NAME_SYMBOL, "Cu", " CU "))
        assertFalse(ok(PeriodicQuestionType.NAME_SYMBOL, "Cu", "copper"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_NUMBER, "Cu", "29"))
        assertFalse(ok(PeriodicQuestionType.SYMBOL_NUMBER, "Cu", "29.5"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Cl", "35.5"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Cl", "35.45"))
        assertFalse(ok(PeriodicQuestionType.SYMBOL_MASS, "Cl", "36"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Zn", "65.4"))
        assertFalse(ok(PeriodicQuestionType.SYMBOL_MASS, "Zn", "65"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Sn", "119"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Sn", "118.7"))
        assertTrue(ok(PeriodicQuestionType.SYMBOL_MASS, "Cu", "63,5"))
        assertFalse(ok(PeriodicQuestionType.SYMBOL_MASS, "Cu", ""))
    }

    @Test
    fun `pickNext avoids repeats within 10-question session and favours box 1`() {
        val rng = Random(99)
        repeat(100) {
            var recent = emptyList<String>()
            var used = emptyList<String>()
            val seq = mutableListOf<String>()
            repeat(10) {
                val pick = PeriodicQuizEngine.pickNext(
                    deck = PeriodicTableData.elements,
                    types = listOf(PeriodicQuestionType.SYMBOL_NAME),
                    recent = recent,
                    used = used,
                    rng = rng
                )
                seq.add(pick.element.symbol)
                used = if (pick.resetUsed) listOf(pick.element.symbol) else used + pick.element.symbol
                recent = (recent + pick.element.symbol).takeLast(5)
            }
            assertEquals(10, seq.toSet().size)
        }

        val h = PeriodicTableData.bySymbol.getValue("H")
        val he = PeriodicTableData.bySymbol.getValue("He")
        val stats = mapOf(
            "H" to com.example.domain.ElementMastery(seen = 3, correct = 3, boxes = mapOf("symbol-name" to 3)),
            "He" to com.example.domain.ElementMastery(seen = 1, correct = 0, boxes = mapOf("symbol-name" to 1))
        )
        var heCount = 0
        repeat(2000) {
            val pick = PeriodicQuizEngine.pickNext(
                deck = listOf(h, he),
                types = listOf(PeriodicQuestionType.SYMBOL_NAME),
                stats = stats,
                rng = rng
            )
            if (pick.element.symbol == "He") heCount++
        }
        assertTrue("Expected He ~1500/2000, got $heCount", heCount in 1350..1650)
    }

    @Test
    fun `PeriodicProgressCodec updates Leitner boxes and round-trips ptp_v1 JSON`() {
        val d0 = PeriodicProgressData()
        val d1 = PeriodicProgressCodec.recordAnswer(d0, "Cu", "symbol-name", isCorrect = true, currentStreak = 1)
        val d2 = PeriodicProgressCodec.recordAnswer(d1, "Cu", "symbol-name", isCorrect = true, currentStreak = 2)
        val d3 = PeriodicProgressCodec.recordAnswer(d2, "Cu", "symbol-name", isCorrect = true, currentStreak = 3)
        assertTrue(d0.stats.isEmpty())
        assertEquals(2, d1.stats["Cu"]?.boxes?.get("symbol-name"))
        assertEquals(3, d3.stats["Cu"]?.boxes?.get("symbol-name"))

        val d4 = PeriodicProgressCodec.recordAnswer(d3, "Cu", "symbol-name", isCorrect = false, currentStreak = 0)
        assertEquals(1, d4.stats["Cu"]?.boxes?.get("symbol-name"))
        assertEquals(4, d4.stats["Cu"]?.seen)
        assertEquals(3, d4.stats["Cu"]?.correct)
        assertEquals(3, d4.bestStreak)

        val json = PeriodicProgressCodec.exportJson(d4)
        val imported = PeriodicProgressCodec.importJson(json)
        assertTrue(imported is PeriodicImportResult.Success)
        val success = imported as PeriodicImportResult.Success
        assertEquals(d4.stats, success.data.stats)
        assertEquals(d4.bestStreak, success.data.bestStreak)

        assertTrue(PeriodicProgressCodec.importJson("nope") is PeriodicImportResult.Failure)
        assertTrue(PeriodicProgressCodec.importJson("""{"version":9,"stats":{}}""") is PeriodicImportResult.Failure)
    }
}
