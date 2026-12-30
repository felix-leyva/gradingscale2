package de.felixlf.gradingscale2.oldapp

/**
 * The scales the old app shipped, as its database holds them. [isShippedId] knows all three (their asset did not change since
 * 2021). [isUntouched] knows only those which this app still ships with the same values: one that is retired or corrected here
 * must leave its list, or a teacher who updates would lose it.
 */
internal object OldDefaultScales {
    /** True for the id of a shipped scale: the same on every install of the old app. */
    fun isShippedId(id: String): Boolean = id in shippedIds

    private val shippedIds = setOf(
        "0d0785cb-9e50-416a-b81d-282abec74e62",
        "2f278043-e754-4ca3-b4f2-1c170290d14b",
        "7bcfa7db-cb5d-41e3-ae2e-9aa8920a8e8e",
    )

    /** True for a scale that this app ships too and the teacher never edited: same name and same set of grades. */
    fun isUntouched(name: String, grades: List<OldGrade>): Boolean {
        val shipped = scales[name] ?: return false
        return grades.size == shipped.size && grades.associate { it.name to it.percentage } == shipped
    }

    private val scales: Map<String, Map<String, Double>> = mapOf(
        "Germany_KMK-Standard-Notenschlüssel für Oberstufe und Abiturprüfungen" to mapOf(
            "15 (1+)" to 0.95,
            "14 (1)" to 0.9,
            "13 (1-)" to 0.85,
            "12 (2+)" to 0.8,
            "11 (2)" to 0.75,
            "10 (2-)" to 0.7,
            "9 (3+)" to 0.65,
            "8 (3)" to 0.6,
            "7 (3-)" to 0.55,
            "6 (4+)" to 0.5,
            "5 (4)" to 0.45,
            "4 (4-)" to 0.4,
            "3 (5+)" to 0.33,
            "2 (5)" to 0.27,
            "1 (5-)" to 0.2,
            "0 (6)" to 0.01,
        ),
    )
}
