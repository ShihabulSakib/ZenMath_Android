package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.ElementMastery
import com.example.domain.PeriodicDeckFilter
import com.example.domain.PeriodicPracticeMode
import com.example.domain.PeriodicTopic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PeriodicMassDisplay(val key: String, val label: String) {
    EXAM("exam", "Exam"),
    PRECISE("precise", "Precise"),
    BOTH("both", "Both");

    companion object {
        fun fromKey(key: String): PeriodicMassDisplay = entries.find { it.key == key } ?: BOTH
    }
}

enum class PeriodicTableShow(val key: String, val label: String) {
    SYMBOLS("symbols", "Symbols"),
    NUMBERS("numbers", "Numbers"),
    MASSES("masses", "Masses");

    companion object {
        fun fromKey(key: String): PeriodicTableShow = entries.find { it.key == key } ?: SYMBOLS
    }
}

data class PeriodicPreferences(
    val optionCount: Int = 4,
    val hscBlocks: Boolean = true,
    val showClassical: Boolean = false,
    val massDisplay: PeriodicMassDisplay = PeriodicMassDisplay.BOTH,
    val autoAdvance: Boolean = false,
    val tableShow: PeriodicTableShow = PeriodicTableShow.SYMBOLS,
    val tableZoom2x: Boolean = false,
    val showLegend: Boolean = false,
    val launcherMode: PeriodicPracticeMode = PeriodicPracticeMode.MCQ,
    val launcherTopics: Set<PeriodicTopic> = PeriodicTopic.entries.toSet(),
    val launcherDeck: PeriodicDeckFilter = PeriodicDeckFilter.ALL,
    val launcherTag: String = "aufbau-exception",
    val launcherLength: Int = 20
)

data class PeriodicProgressData(
    val stats: Map<String, ElementMastery> = emptyMap(),
    val bestStreak: Int = 0,
    val prefs: PeriodicPreferences = PeriodicPreferences()
)

sealed class PeriodicImportResult {
    data class Success(val data: PeriodicProgressData) : PeriodicImportResult()
    data class Failure(val error: String) : PeriodicImportResult()
}

/**
 * Pure-Kotlin codec & Leitner updater compatible with PeriodicPractice `ptp.v1` JSON backups.
 */
object PeriodicProgressCodec {
    const val VERSION = 1

    fun recordAnswer(
        data: PeriodicProgressData,
        symbol: String,
        typeKey: String,
        isCorrect: Boolean,
        currentStreak: Int = 0
    ): PeriodicProgressData {
        val prev = data.stats[symbol] ?: ElementMastery()
        val prevBox = prev.boxes[typeKey] ?: 1
        val nextBox = if (isCorrect) (prevBox + 1).coerceAtMost(3) else 1
        val nextMastery = ElementMastery(
            seen = prev.seen + 1,
            correct = prev.correct + if (isCorrect) 1 else 0,
            boxes = prev.boxes + (typeKey to nextBox)
        )
        return data.copy(
            stats = data.stats + (symbol to nextMastery),
            bestStreak = maxOf(data.bestStreak, currentStreak)
        )
    }

    fun resetProgress(data: PeriodicProgressData): PeriodicProgressData =
        PeriodicProgressData(stats = emptyMap(), bestStreak = 0, prefs = data.prefs)

    fun toJsonObject(data: PeriodicProgressData, includeAppTag: Boolean = true): SimpleJsonObject {
        val root = SimpleJsonObject()
        if (includeAppTag) root.put("app", "ptp")
        root.put("version", VERSION)

        val statsObj = SimpleJsonObject()
        for ((sym, mastery) in data.stats) {
            val mObj = SimpleJsonObject()
            mObj.put("seen", mastery.seen)
            mObj.put("correct", mastery.correct)
            val boxesObj = SimpleJsonObject()
            for ((typeKey, box) in mastery.boxes) {
                boxesObj.put(typeKey, box)
            }
            mObj.put("boxes", boxesObj)
            statsObj.put(sym, mObj)
        }
        root.put("stats", statsObj)
        root.put("bestStreak", data.bestStreak)

        val p = data.prefs
        val settingsObj = SimpleJsonObject()
        settingsObj.put("optionCount", p.optionCount)
        settingsObj.put("hscBlocks", p.hscBlocks)
        settingsObj.put("showClassical", p.showClassical)
        settingsObj.put("massDisplay", p.massDisplay.key)
        settingsObj.put("autoAdvance", p.autoAdvance)
        settingsObj.put("tableShow", p.tableShow.key)
        settingsObj.put("zoom", if (p.tableZoom2x) 2 else 1)
        settingsObj.put("legend", p.showLegend)

        val launcherObj = SimpleJsonObject()
        launcherObj.put("mode", p.launcherMode.key)
        val topicsArr = SimpleJsonArray()
        for (t in PeriodicTopic.entries) {
            if (t in p.launcherTopics) topicsArr.put(t.key)
        }
        launcherObj.put("topics", topicsArr)
        launcherObj.put("deck", p.launcherDeck.key)
        launcherObj.put("tag", p.launcherTag)
        launcherObj.put("length", p.launcherLength)
        settingsObj.put("launcher", launcherObj)

        root.put("settings", settingsObj)
        return root
    }

    fun exportJson(data: PeriodicProgressData): String = toJsonObject(data, includeAppTag = true).toJsonString()

    fun importJson(text: String, fallbackPrefs: PeriodicPreferences = PeriodicPreferences()): PeriodicImportResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return PeriodicImportResult.Failure("not valid JSON")
        val root = try {
            SimpleJsonObject.parse(trimmed)
        } catch (_: Exception) {
            return PeriodicImportResult.Failure("not valid JSON")
        }

        val rawVersion = root.opt("version")
        if (rawVersion !is Number) {
            return PeriodicImportResult.Failure("missing version")
        }
        val version = rawVersion.toInt()
        if (version > VERSION) {
            return PeriodicImportResult.Failure("made by a newer app version")
        }
        val statsObj = root.optJSONObject("stats")
            ?: return PeriodicImportResult.Failure("missing stats")

        val stats = parseStats(statsObj)
        val bestStreak = root.optInt("bestStreak", 0).coerceAtLeast(0)
        val prefs = parsePrefs(root.optJSONObject("settings"), fallbackPrefs)

        return PeriodicImportResult.Success(
            PeriodicProgressData(
                stats = stats,
                bestStreak = bestStreak,
                prefs = prefs
            )
        )
    }

    fun parseStats(statsObj: SimpleJsonObject?): Map<String, ElementMastery> {
        if (statsObj == null) return emptyMap()
        val out = LinkedHashMap<String, ElementMastery>()
        for (sym in statsObj.keySet()) {
            val sObj = statsObj.optJSONObject(sym) ?: continue
            val seen = sObj.optInt("seen", 0).coerceAtLeast(0)
            val correct = sObj.optInt("correct", 0).coerceAtLeast(0)
            val boxesObj = sObj.optJSONObject("boxes")
            val boxes = LinkedHashMap<String, Int>()
            if (boxesObj != null) {
                for (tKey in boxesObj.keySet()) {
                    val b = boxesObj.optInt(tKey, 1).coerceIn(1, 3)
                    boxes[tKey] = b
                }
            }
            out[sym] = ElementMastery(seen = seen, correct = correct, boxes = boxes)
        }
        return out
    }

    fun parsePrefs(settingsObj: SimpleJsonObject?, fallback: PeriodicPreferences = PeriodicPreferences()): PeriodicPreferences {
        if (settingsObj == null) return fallback
        val optionCount = if (settingsObj.optInt("optionCount", fallback.optionCount) == 6) 6 else 4
        val hscBlocks = settingsObj.optBoolean("hscBlocks", fallback.hscBlocks)
        val showClassical = settingsObj.optBoolean("showClassical", fallback.showClassical)
        val massDisplay = PeriodicMassDisplay.fromKey(settingsObj.optString("massDisplay", fallback.massDisplay.key))
        val autoAdvance = settingsObj.optBoolean("autoAdvance", fallback.autoAdvance)
        val tableShow = PeriodicTableShow.fromKey(settingsObj.optString("tableShow", fallback.tableShow.key))
        val zoom2x = settingsObj.optInt("zoom", if (fallback.tableZoom2x) 2 else 1) == 2
        val legend = settingsObj.optBoolean("legend", fallback.showLegend)

        val lObj = settingsObj.optJSONObject("launcher")
        val launcherMode = if (lObj != null) {
            PeriodicPracticeMode.fromKey(lObj.optString("mode", fallback.launcherMode.key))
        } else fallback.launcherMode

        val topicsArr = lObj?.optJSONArray("topics")
        val parsedTopics = if (topicsArr != null) {
            val set = LinkedHashSet<PeriodicTopic>()
            for (i in 0 until topicsArr.length()) {
                PeriodicTopic.fromKey(topicsArr.optString(i, ""))?.let { set.add(it) }
            }
            set.ifEmpty { fallback.launcherTopics }
        } else {
            fallback.launcherTopics
        }

        val launcherDeck = if (lObj != null) {
            PeriodicDeckFilter.fromKey(lObj.optString("deck", fallback.launcherDeck.key))
        } else fallback.launcherDeck

        val rawTag = lObj?.optString("tag", fallback.launcherTag) ?: fallback.launcherTag
        val launcherTag = if (rawTag in PeriodicTableData.allTags) rawTag else fallback.launcherTag

        val rawLen = lObj?.optInt("length", fallback.launcherLength) ?: fallback.launcherLength
        val launcherLength = if (rawLen in listOf(0, 10, 20, 40)) rawLen else fallback.launcherLength

        return PeriodicPreferences(
            optionCount = optionCount,
            hscBlocks = hscBlocks,
            showClassical = showClassical,
            massDisplay = massDisplay,
            autoAdvance = autoAdvance,
            tableShow = tableShow,
            tableZoom2x = zoom2x,
            showLegend = legend,
            launcherMode = launcherMode,
            launcherTopics = parsedTopics,
            launcherDeck = launcherDeck,
            launcherTag = launcherTag,
            launcherLength = launcherLength
        )
    }
}

class PeriodicProgressStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zenmath_periodic_prefs", Context.MODE_PRIVATE)

    private val _progressFlow = MutableStateFlow(load())
    val progressFlow: StateFlow<PeriodicProgressData> = _progressFlow.asStateFlow()

    private fun load(): PeriodicProgressData {
        val raw = prefs.getString(KEY_STATE_JSON, null) ?: return PeriodicProgressData()
        return when (val res = PeriodicProgressCodec.importJson(raw)) {
            is PeriodicImportResult.Success -> res.data
            is PeriodicImportResult.Failure -> PeriodicProgressData()
        }
    }

    private fun persist(next: PeriodicProgressData) {
        prefs.edit()
            .putString(KEY_STATE_JSON, PeriodicProgressCodec.exportJson(next))
            .apply()
        _progressFlow.value = next
    }

    fun recordAnswer(symbol: String, typeKey: String, isCorrect: Boolean, currentStreak: Int) {
        val updated = PeriodicProgressCodec.recordAnswer(
            data = _progressFlow.value,
            symbol = symbol,
            typeKey = typeKey,
            isCorrect = isCorrect,
            currentStreak = currentStreak
        )
        persist(updated)
    }

    fun updatePrefs(transform: (PeriodicPreferences) -> PeriodicPreferences) {
        val current = _progressFlow.value
        val next = current.copy(prefs = transform(current.prefs))
        persist(next)
    }

    fun resetStats() {
        persist(PeriodicProgressCodec.resetProgress(_progressFlow.value))
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _progressFlow.value = PeriodicProgressData()
    }

    fun exportJson(): String = PeriodicProgressCodec.exportJson(_progressFlow.value)

    fun importJson(text: String): PeriodicImportResult {
        val res = PeriodicProgressCodec.importJson(text, _progressFlow.value.prefs)
        if (res is PeriodicImportResult.Success) {
            persist(res.data)
        }
        return res
    }

    companion object {
        private const val KEY_STATE_JSON = "ptp_v1_json"
    }
}
