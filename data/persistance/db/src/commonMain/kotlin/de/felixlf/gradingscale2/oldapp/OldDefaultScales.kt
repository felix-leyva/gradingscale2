package de.felixlf.gradingscale2.oldapp

/**
 * The scales the old app shipped, as its database holds them. Frozen: it describes released versions (their asset did not
 * change since 2021), not the built-in scales of this app.
 */
internal object OldDefaultScales {
    /** True for the id of a shipped scale: the same on every install of the old app. */
    fun isShippedId(id: String): Boolean = id in shippedIds

    private val shippedIds = setOf(
        "0d0785cb-9e50-416a-b81d-282abec74e62",
        "2f278043-e754-4ca3-b4f2-1c170290d14b",
        "7bcfa7db-cb5d-41e3-ae2e-9aa8920a8e8e",
    )

    /** True for a shipped scale the teacher never edited: same name and same set of grades. */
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
        "Germany_Grundschule" to mapOf(
            "1" to 0.92,
            "2" to 0.81,
            "3" to 0.67,
            "4" to 0.5,
            "5" to 0.23,
            "6" to 0.01,
        ),
        "Germany_Hamburg STS7-STS10" to mapOf(
            "E1+" to 0.98,
            "E1" to 0.94,
            "E1-" to 0.9,
            "E2+" to 0.87,
            "E2" to 0.84,
            "E2-" to 0.8,
            "E3+" to 0.75,
            "E3" to 0.7,
            "E3-" to 0.65,
            "E4+" to 0.6,
            "E4" to 0.5,
            "E4-" to 0.49,
            "G2+" to 0.48,
            "G2-" to 0.45,
            "G3+" to 0.42,
            "G3" to 0.4,
            "G3-" to 0.37,
            "G4+" to 0.35,
            "G4" to 0.32,
            "G4-" to 0.29,
            "G5+" to 0.23,
            "G5" to 0.17,
            "G5-" to 0.12,
        ),
    )
}
