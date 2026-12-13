package com.example.data

enum class ElementCategory(val key: String, val label: String) {
    ALKALI_METAL("alkali-metal", "Alkali metal"),
    ALKALINE_EARTH_METAL("alkaline-earth-metal", "Alkaline earth metal"),
    TRANSITION_METAL("transition-metal", "Transition metal"),
    POST_TRANSITION_METAL("post-transition-metal", "Post-transition metal"),
    METALLOID("metalloid", "Metalloid"),
    REACTIVE_NONMETAL("reactive-nonmetal", "Nonmetal"),
    HALOGEN("halogen", "Halogen"),
    NOBLE_GAS("noble-gas", "Noble gas"),
    LANTHANOID("lanthanoid", "Lanthanoid"),
    ACTINOID("actinoid", "Actinoid");

    companion object {
        fun fromKey(key: String): ElementCategory = entries.find { it.key == key } ?: REACTIVE_NONMETAL
    }
}

enum class MassSource(val key: String) {
    USER("user"),
    SCHOOL("school"),
    DERIVED("derived")
}

data class PeriodicElement(
    val atomicNumber: Int,
    val symbol: String,
    val name: String,
    val alternateNames: List<String>,
    val period: Int,
    val iupacGroup: Int?,
    val classicalGroup: String?,
    val block: String,
    val hscBlock: String,
    val category: ElementCategory,
    val gridRow: Int,
    val gridCol: Int,
    val isAufbauException: Boolean,
    val examTags: List<String>,
    val atomicMass: Double,
    val atomicMassPrecise: Double,
    val massSource: MassSource,
    val massIsApprox: Boolean = false
) {
    val isFSeries: Boolean get() = iupacGroup == null
}

data class OtherCell(
    val atomicNumber: Int,
    val symbol: String,
    val gridRow: Int,
    val gridCol: Int
)

data class SeriesPlaceholder(
    val gridRow: Int,
    val gridCol: Int,
    val label: String
)

/**
 * Complete Periodic Table Practice dataset ported from PeriodicPractice (HSC & Engineering Admission).
 * Contains 59 essential elements (27 user, 12 school, 20 derived) and 59 dimmed context cells (118 total).
 */
object PeriodicTableData {
    const val GRID_COLUMNS = 18
    const val GRID_ROWS = 10
    const val SPACER_ROW = 8
    const val ESSENTIAL_COUNT = 59
    const val USER_MASS_COUNT = 27
    const val SCHOOL_MASS_COUNT = 12
    const val DERIVED_MASS_COUNT = 20

    val classicalGroups: List<String?> = listOf(
        null, "IA", "IIA", "IIIB", "IVB", "VB", "VIB", "VIIB",
        "VIIIB", "VIIIB", "VIIIB", "IB", "IIB", "IIIA", "IVA", "VA", "VIA", "VIIA", "VIIIA"
    )

    val seriesPlaceholders: List<SeriesPlaceholder> = listOf(
        SeriesPlaceholder(gridRow = 6, gridCol = 3, label = "57-71"),
        SeriesPlaceholder(gridRow = 7, gridCol = 3, label = "89-103")
    )

    val tagLabels: Map<String, String> = linkedMapOf(
        "period-1-4" to "Periods 1–4",
        "main-group" to "Main group",
        "reactivity-series" to "Reactivity series",
        "flame-test" to "Flame test",
        "diagonal-relationship" to "Diagonal relationship",
        "no-flame-color-group2" to "No flame colour (Gr 2)",
        "pnictogen" to "Pnictogen",
        "chalcogen" to "Chalcogen",
        "3d-series" to "3d series",
        "non-transition-d-block" to "Non-transition d-block",
        "aufbau-exception" to "Aufbau exception",
        "hsc-toxic-heavy-metal" to "Toxic heavy metal",
        "coinage-metal" to "Coinage metal",
        "liquid-at-rt" to "Liquid at RT",
        "inert-pair-effect" to "Inert pair effect",
        "hsc-d-block-41-rule" to "HSC d-block (41 rule)"
    )

    val elements: List<PeriodicElement> = listOf(
        PeriodicElement(1, "H", "Hydrogen", emptyList(), 1, 1, "IA", "s", "s", ElementCategory.REACTIVE_NONMETAL, 1, 1, false, listOf("period-1-4", "main-group", "reactivity-series"), 1.0, 1.008, MassSource.USER),
        PeriodicElement(2, "He", "Helium", emptyList(), 1, 18, "VIIIA", "s", "s", ElementCategory.NOBLE_GAS, 1, 18, false, listOf("period-1-4", "main-group"), 4.0, 4.0, MassSource.SCHOOL),
        PeriodicElement(3, "Li", "Lithium", emptyList(), 2, 1, "IA", "s", "s", ElementCategory.ALKALI_METAL, 2, 1, false, listOf("period-1-4", "main-group", "flame-test", "diagonal-relationship", "reactivity-series"), 7.0, 6.94, MassSource.SCHOOL),
        PeriodicElement(4, "Be", "Beryllium", emptyList(), 2, 2, "IIA", "s", "s", ElementCategory.ALKALINE_EARTH_METAL, 2, 2, false, listOf("period-1-4", "main-group", "no-flame-color-group2", "diagonal-relationship"), 9.0, 9.01, MassSource.SCHOOL),
        PeriodicElement(5, "B", "Boron", emptyList(), 2, 13, "IIIA", "p", "p", ElementCategory.METALLOID, 2, 13, false, listOf("period-1-4", "main-group", "diagonal-relationship"), 11.0, 10.81, MassSource.SCHOOL),
        PeriodicElement(6, "C", "Carbon", emptyList(), 2, 14, "IVA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 2, 14, false, listOf("period-1-4", "main-group"), 12.0, 12.01, MassSource.USER),
        PeriodicElement(7, "N", "Nitrogen", emptyList(), 2, 15, "VA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 2, 15, false, listOf("period-1-4", "main-group", "pnictogen"), 14.0, 14.01, MassSource.USER),
        PeriodicElement(8, "O", "Oxygen", emptyList(), 2, 16, "VIA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 2, 16, false, listOf("period-1-4", "main-group", "chalcogen"), 16.0, 16.0, MassSource.USER),
        PeriodicElement(9, "F", "Fluorine", emptyList(), 2, 17, "VIIA", "p", "p", ElementCategory.HALOGEN, 2, 17, false, listOf("period-1-4", "main-group"), 19.0, 19.0, MassSource.SCHOOL),
        PeriodicElement(10, "Ne", "Neon", emptyList(), 2, 18, "VIIIA", "p", "p", ElementCategory.NOBLE_GAS, 2, 18, false, listOf("period-1-4", "main-group"), 20.0, 20.18, MassSource.SCHOOL),
        PeriodicElement(11, "Na", "Sodium", listOf("Natrium"), 3, 1, "IA", "s", "s", ElementCategory.ALKALI_METAL, 3, 1, false, listOf("period-1-4", "main-group", "flame-test", "reactivity-series"), 23.0, 22.99, MassSource.USER),
        PeriodicElement(12, "Mg", "Magnesium", emptyList(), 3, 2, "IIA", "s", "s", ElementCategory.ALKALINE_EARTH_METAL, 3, 2, false, listOf("period-1-4", "main-group", "no-flame-color-group2", "diagonal-relationship", "reactivity-series"), 24.0, 24.31, MassSource.USER),
        PeriodicElement(13, "Al", "Aluminium", listOf("Aluminum"), 3, 13, "IIIA", "p", "p", ElementCategory.POST_TRANSITION_METAL, 3, 13, false, listOf("period-1-4", "main-group", "diagonal-relationship", "reactivity-series"), 27.0, 26.98, MassSource.USER),
        PeriodicElement(14, "Si", "Silicon", emptyList(), 3, 14, "IVA", "p", "p", ElementCategory.METALLOID, 3, 14, false, listOf("period-1-4", "main-group", "diagonal-relationship"), 28.0, 28.09, MassSource.SCHOOL),
        PeriodicElement(15, "P", "Phosphorus", emptyList(), 3, 15, "VA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 3, 15, false, listOf("period-1-4", "main-group", "pnictogen"), 31.0, 30.97, MassSource.USER),
        PeriodicElement(16, "S", "Sulfur", listOf("Sulphur"), 3, 16, "VIA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 3, 16, false, listOf("period-1-4", "main-group", "chalcogen"), 32.0, 32.06, MassSource.USER),
        PeriodicElement(17, "Cl", "Chlorine", emptyList(), 3, 17, "VIIA", "p", "p", ElementCategory.HALOGEN, 3, 17, false, listOf("period-1-4", "main-group"), 35.5, 35.45, MassSource.USER),
        PeriodicElement(18, "Ar", "Argon", emptyList(), 3, 18, "VIIIA", "p", "p", ElementCategory.NOBLE_GAS, 3, 18, false, listOf("period-1-4", "main-group"), 40.0, 39.95, MassSource.SCHOOL),
        PeriodicElement(19, "K", "Potassium", listOf("Kalium"), 4, 1, "IA", "s", "s", ElementCategory.ALKALI_METAL, 4, 1, false, listOf("period-1-4", "main-group", "flame-test", "reactivity-series"), 39.1, 39.1, MassSource.USER),
        PeriodicElement(20, "Ca", "Calcium", emptyList(), 4, 2, "IIA", "s", "s", ElementCategory.ALKALINE_EARTH_METAL, 4, 2, false, listOf("period-1-4", "main-group", "flame-test", "reactivity-series"), 40.0, 40.08, MassSource.USER),
        PeriodicElement(21, "Sc", "Scandium", emptyList(), 4, 3, "IIIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 3, false, listOf("period-1-4", "3d-series", "non-transition-d-block"), 45.0, 44.96, MassSource.DERIVED),
        PeriodicElement(22, "Ti", "Titanium", emptyList(), 4, 4, "IVB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 4, false, listOf("period-1-4", "3d-series"), 48.0, 47.87, MassSource.DERIVED),
        PeriodicElement(23, "V", "Vanadium", emptyList(), 4, 5, "VB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 5, false, listOf("period-1-4", "3d-series"), 51.0, 50.94, MassSource.DERIVED),
        PeriodicElement(24, "Cr", "Chromium", emptyList(), 4, 6, "VIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 6, true, listOf("period-1-4", "3d-series", "aufbau-exception", "hsc-toxic-heavy-metal"), 52.0, 52.0, MassSource.USER),
        PeriodicElement(25, "Mn", "Manganese", emptyList(), 4, 7, "VIIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 7, false, listOf("period-1-4", "3d-series"), 54.93, 54.94, MassSource.USER),
        PeriodicElement(26, "Fe", "Iron", listOf("Ferrum"), 4, 8, "VIIIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 8, false, listOf("period-1-4", "3d-series", "reactivity-series"), 55.85, 55.85, MassSource.USER),
        PeriodicElement(27, "Co", "Cobalt", emptyList(), 4, 9, "VIIIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 9, false, listOf("period-1-4", "3d-series"), 59.0, 58.93, MassSource.USER),
        PeriodicElement(28, "Ni", "Nickel", emptyList(), 4, 10, "VIIIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 10, false, listOf("period-1-4", "3d-series", "reactivity-series"), 58.7, 58.69, MassSource.USER),
        PeriodicElement(29, "Cu", "Copper", listOf("Cuprum"), 4, 11, "IB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 11, true, listOf("period-1-4", "3d-series", "aufbau-exception", "flame-test", "coinage-metal", "reactivity-series"), 63.5, 63.55, MassSource.USER),
        PeriodicElement(30, "Zn", "Zinc", emptyList(), 4, 12, "IIB", "d", "d", ElementCategory.TRANSITION_METAL, 4, 12, false, listOf("period-1-4", "3d-series", "non-transition-d-block", "reactivity-series"), 65.4, 65.38, MassSource.USER),
        PeriodicElement(31, "Ga", "Gallium", emptyList(), 4, 13, "IIIA", "p", "p", ElementCategory.POST_TRANSITION_METAL, 4, 13, false, listOf("period-1-4", "main-group"), 69.7, 69.72, MassSource.DERIVED),
        PeriodicElement(32, "Ge", "Germanium", emptyList(), 4, 14, "IVA", "p", "p", ElementCategory.METALLOID, 4, 14, false, listOf("period-1-4", "main-group"), 72.6, 72.63, MassSource.DERIVED),
        PeriodicElement(33, "As", "Arsenic", emptyList(), 4, 15, "VA", "p", "p", ElementCategory.METALLOID, 4, 15, false, listOf("period-1-4", "main-group", "pnictogen", "hsc-toxic-heavy-metal"), 74.9, 74.92, MassSource.USER),
        PeriodicElement(34, "Se", "Selenium", emptyList(), 4, 16, "VIA", "p", "p", ElementCategory.REACTIVE_NONMETAL, 4, 16, false, listOf("period-1-4", "main-group", "chalcogen"), 79.0, 78.97, MassSource.SCHOOL),
        PeriodicElement(35, "Br", "Bromine", emptyList(), 4, 17, "VIIA", "p", "p", ElementCategory.HALOGEN, 4, 17, false, listOf("period-1-4", "main-group", "liquid-at-rt"), 80.0, 79.9, MassSource.USER),
        PeriodicElement(36, "Kr", "Krypton", emptyList(), 4, 18, "VIIIA", "p", "p", ElementCategory.NOBLE_GAS, 4, 18, false, listOf("period-1-4", "main-group"), 84.0, 83.8, MassSource.DERIVED),
        PeriodicElement(37, "Rb", "Rubidium", emptyList(), 5, 1, "IA", "s", "s", ElementCategory.ALKALI_METAL, 5, 1, false, listOf("main-group", "flame-test"), 85.5, 85.47, MassSource.DERIVED),
        PeriodicElement(38, "Sr", "Strontium", emptyList(), 5, 2, "IIA", "s", "s", ElementCategory.ALKALINE_EARTH_METAL, 5, 2, false, listOf("main-group", "flame-test"), 87.6, 87.62, MassSource.DERIVED),
        PeriodicElement(42, "Mo", "Molybdenum", emptyList(), 5, 6, "VIB", "d", "d", ElementCategory.TRANSITION_METAL, 5, 6, true, listOf("aufbau-exception"), 96.0, 95.95, MassSource.DERIVED),
        PeriodicElement(46, "Pd", "Palladium", emptyList(), 5, 10, "VIIIB", "d", "d", ElementCategory.TRANSITION_METAL, 5, 10, true, listOf("aufbau-exception"), 106.4, 106.42, MassSource.DERIVED),
        PeriodicElement(47, "Ag", "Silver", listOf("Argentum"), 5, 11, "IB", "d", "d", ElementCategory.TRANSITION_METAL, 5, 11, true, listOf("aufbau-exception", "coinage-metal", "reactivity-series"), 108.0, 107.87, MassSource.USER),
        PeriodicElement(48, "Cd", "Cadmium", emptyList(), 5, 12, "IIB", "d", "d", ElementCategory.TRANSITION_METAL, 5, 12, false, listOf("non-transition-d-block", "hsc-toxic-heavy-metal"), 112.4, 112.41, MassSource.DERIVED),
        PeriodicElement(50, "Sn", "Tin", listOf("Stannum"), 5, 14, "IVA", "p", "p", ElementCategory.POST_TRANSITION_METAL, 5, 14, false, listOf("main-group", "reactivity-series", "inert-pair-effect"), 119.0, 118.71, MassSource.SCHOOL),
        PeriodicElement(51, "Sb", "Antimony", listOf("Stibium"), 5, 15, "VA", "p", "p", ElementCategory.METALLOID, 5, 15, false, listOf("main-group", "pnictogen", "inert-pair-effect"), 121.8, 121.76, MassSource.DERIVED),
        PeriodicElement(52, "Te", "Tellurium", emptyList(), 5, 16, "VIA", "p", "p", ElementCategory.METALLOID, 5, 16, false, listOf("main-group", "chalcogen"), 127.6, 127.6, MassSource.DERIVED),
        PeriodicElement(53, "I", "Iodine", emptyList(), 5, 17, "VIIA", "p", "p", ElementCategory.HALOGEN, 5, 17, false, listOf("main-group"), 127.0, 126.9, MassSource.USER),
        PeriodicElement(54, "Xe", "Xenon", emptyList(), 5, 18, "VIIIA", "p", "p", ElementCategory.NOBLE_GAS, 5, 18, false, listOf("main-group"), 131.3, 131.29, MassSource.DERIVED),
        PeriodicElement(55, "Cs", "Caesium", listOf("Cesium"), 6, 1, "IA", "s", "s", ElementCategory.ALKALI_METAL, 6, 1, false, listOf("main-group", "flame-test"), 133.0, 132.91, MassSource.DERIVED),
        PeriodicElement(56, "Ba", "Barium", emptyList(), 6, 2, "IIA", "s", "s", ElementCategory.ALKALINE_EARTH_METAL, 6, 2, false, listOf("main-group", "flame-test", "reactivity-series"), 137.0, 137.33, MassSource.USER),
        PeriodicElement(57, "La", "Lanthanum", emptyList(), 6, null, null, "f", "d", ElementCategory.LANTHANOID, 9, 4, true, listOf("aufbau-exception", "hsc-d-block-41-rule"), 139.0, 138.91, MassSource.DERIVED),
        PeriodicElement(78, "Pt", "Platinum", emptyList(), 6, 10, "VIIIB", "d", "d", ElementCategory.TRANSITION_METAL, 6, 10, true, listOf("aufbau-exception", "reactivity-series"), 195.0, 195.08, MassSource.SCHOOL),
        PeriodicElement(79, "Au", "Gold", listOf("Aurum"), 6, 11, "IB", "d", "d", ElementCategory.TRANSITION_METAL, 6, 11, true, listOf("aufbau-exception", "coinage-metal", "reactivity-series"), 197.0, 196.97, MassSource.USER),
        PeriodicElement(80, "Hg", "Mercury", listOf("Hydrargyrum", "Quicksilver"), 6, 12, "IIB", "d", "d", ElementCategory.TRANSITION_METAL, 6, 12, false, listOf("non-transition-d-block", "hsc-toxic-heavy-metal", "reactivity-series", "liquid-at-rt"), 200.5, 200.59, MassSource.USER),
        PeriodicElement(82, "Pb", "Lead", listOf("Plumbum"), 6, 14, "IVA", "p", "p", ElementCategory.POST_TRANSITION_METAL, 6, 14, false, listOf("main-group", "hsc-toxic-heavy-metal", "reactivity-series", "inert-pair-effect"), 207.0, 207.2, MassSource.USER),
        PeriodicElement(83, "Bi", "Bismuth", emptyList(), 6, 15, "VA", "p", "p", ElementCategory.POST_TRANSITION_METAL, 6, 15, false, listOf("main-group", "pnictogen", "inert-pair-effect"), 209.0, 208.98, MassSource.DERIVED),
        PeriodicElement(86, "Rn", "Radon", emptyList(), 6, 18, "VIIIA", "p", "p", ElementCategory.NOBLE_GAS, 6, 18, false, listOf("main-group"), 222.0, 222.0, MassSource.DERIVED, massIsApprox = true),
        PeriodicElement(89, "Ac", "Actinium", emptyList(), 7, null, null, "f", "d", ElementCategory.ACTINOID, 10, 4, true, listOf("aufbau-exception", "hsc-d-block-41-rule"), 227.0, 227.0, MassSource.DERIVED, massIsApprox = true),
        PeriodicElement(90, "Th", "Thorium", emptyList(), 7, null, null, "f", "d", ElementCategory.ACTINOID, 10, 5, true, listOf("aufbau-exception", "hsc-d-block-41-rule"), 232.0, 232.04, MassSource.DERIVED),
        PeriodicElement(92, "U", "Uranium", emptyList(), 7, null, null, "f", "f", ElementCategory.ACTINOID, 10, 7, true, listOf("aufbau-exception"), 238.0, 238.03, MassSource.SCHOOL)
    )

    val otherCells: List<OtherCell> = listOf(
        OtherCell(39, "Y", 5, 3),
        OtherCell(40, "Zr", 5, 4),
        OtherCell(41, "Nb", 5, 5),
        OtherCell(43, "Tc", 5, 7),
        OtherCell(44, "Ru", 5, 8),
        OtherCell(45, "Rh", 5, 9),
        OtherCell(49, "In", 5, 13),
        OtherCell(58, "Ce", 9, 5),
        OtherCell(59, "Pr", 9, 6),
        OtherCell(60, "Nd", 9, 7),
        OtherCell(61, "Pm", 9, 8),
        OtherCell(62, "Sm", 9, 9),
        OtherCell(63, "Eu", 9, 10),
        OtherCell(64, "Gd", 9, 11),
        OtherCell(65, "Tb", 9, 12),
        OtherCell(66, "Dy", 9, 13),
        OtherCell(67, "Ho", 9, 14),
        OtherCell(68, "Er", 9, 15),
        OtherCell(69, "Tm", 9, 16),
        OtherCell(70, "Yb", 9, 17),
        OtherCell(71, "Lu", 9, 18),
        OtherCell(72, "Hf", 6, 4),
        OtherCell(73, "Ta", 6, 5),
        OtherCell(74, "W", 6, 6),
        OtherCell(75, "Re", 6, 7),
        OtherCell(76, "Os", 6, 8),
        OtherCell(77, "Ir", 6, 9),
        OtherCell(81, "Tl", 6, 13),
        OtherCell(84, "Po", 6, 16),
        OtherCell(85, "At", 6, 17),
        OtherCell(87, "Fr", 7, 1),
        OtherCell(88, "Ra", 7, 2),
        OtherCell(91, "Pa", 10, 6),
        OtherCell(93, "Np", 10, 8),
        OtherCell(94, "Pu", 10, 9),
        OtherCell(95, "Am", 10, 10),
        OtherCell(96, "Cm", 10, 11),
        OtherCell(97, "Bk", 10, 12),
        OtherCell(98, "Cf", 10, 13),
        OtherCell(99, "Es", 10, 14),
        OtherCell(100, "Fm", 10, 15),
        OtherCell(101, "Md", 10, 16),
        OtherCell(102, "No", 10, 17),
        OtherCell(103, "Lr", 10, 18),
        OtherCell(104, "Rf", 7, 4),
        OtherCell(105, "Db", 7, 5),
        OtherCell(106, "Sg", 7, 6),
        OtherCell(107, "Bh", 7, 7),
        OtherCell(108, "Hs", 7, 8),
        OtherCell(109, "Mt", 7, 9),
        OtherCell(110, "Ds", 7, 10),
        OtherCell(111, "Rg", 7, 11),
        OtherCell(112, "Cn", 7, 12),
        OtherCell(113, "Nh", 7, 13),
        OtherCell(114, "Fl", 7, 14),
        OtherCell(115, "Mc", 7, 15),
        OtherCell(116, "Lv", 7, 16),
        OtherCell(117, "Ts", 7, 17),
        OtherCell(118, "Og", 7, 18)
    )

    val bySymbol: Map<String, PeriodicElement> = elements.associateBy { it.symbol }

    val allTags: List<String> = buildList {
        val seen = LinkedHashSet<String>()
        for (el in elements) {
            for (tag in el.examTags) {
                if (seen.add(tag)) add(tag)
            }
        }
    }
}
