package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** Real shapes from grade_in_scale.json ("Germany · Grundschule", Niedersachsen and the 16-grade KMK Oberstufe scale). */
internal object ShippedScaleFixtures {
    val grundschule: GradeScale = scaleOf(
        id = "grundschule",
        "1" to 0.92,
        "2" to 0.81,
        "3" to 0.67,
        "4" to 0.5,
        "5" to 0.23,
        "6" to 0.01,
    )

    /** "Niedersachsen Französisch und Spanisch": fractional thresholds 0.875 / 0.625 round half-up to 88 / 63. */
    val nds: GradeScale = scaleOf(
        id = "nds",
        "1" to 0.875,
        "2" to 0.75,
        "3" to 0.625,
        "4" to 0.5,
        "5" to 0.25,
        "6" to 0.0,
    )

    val kmk: GradeScale = scaleOf(
        id = "kmk",
        "15 (1+)" to 0.95, "14 (1)" to 0.9, "13 (1-)" to 0.85, "12 (2+)" to 0.8,
        "11 (2)" to 0.75, "10 (2-)" to 0.7, "9 (3+)" to 0.65, "8 (3)" to 0.6,
        "7 (3-)" to 0.55, "6 (4+)" to 0.5, "5 (4)" to 0.45, "4 (4-)" to 0.4,
        "3 (5+)" to 0.33, "2 (5)" to 0.27, "1 (5-)" to 0.2, "0 (6)" to 0.01,
    )

    /** Seven / eight grades: the boundary of [Levels.AUTO_CUSTOM_GRADE_THRESHOLD]. */
    fun scaleWithGrades(count: Int): GradeScale = scaleOf(
        id = "s$count",
        *(0 until count).map { index -> "G${index + 1}" to (count - 1 - index) / count.toDouble() }.toTypedArray(),
    )

    /** Levels named "L<i>" with ids "id<i>" (1-based) and the given starts in hundredths. */
    fun levels(vararg startHundredths: Int): PersistentList<CustomLevel> = startHundredths
        .mapIndexed { index, start -> CustomLevel(id = "id${index + 1}", name = "L${index + 1}", startPercent = start / 100.0) }
        .toPersistentList()

    fun PersistentList<CustomLevel>.startHundredths(): List<Int> = map { kotlin.math.round(it.startPercent * 100).toInt() }

    private fun scaleOf(id: String, vararg grades: Pair<String, Double>): GradeScale = GradeScale(
        id = id,
        gradeScaleName = id,
        totalPoints = 100.0,
        grades = grades.map { (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = id, nameOfScale = id, uuid = "$id-$name")
        }.toPersistentList(),
    )
}
