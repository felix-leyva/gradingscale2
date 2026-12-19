package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.LevelPresetLabel
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.math.roundToInt

/** Real shapes from grade_in_scale.json (Grundschule, KMK Oberstufe, Mexico SEP) plus English default names. */
internal object LevelsTestFixtures {
    val names: LevelDefaultNames = LevelDefaultNames(
        presetLabels = persistentMapOf(
            LevelPresetLabel.EXCELLENT to "Excellent",
            LevelPresetLabel.VERY_GOOD to "Very good",
            LevelPresetLabel.GOOD to "Good",
            LevelPresetLabel.SATISFACTORY to "Satisfactory",
            LevelPresetLabel.SUFFICIENT to "Sufficient",
            LevelPresetLabel.BASIC to "Basic",
            LevelPresetLabel.NOT_YET to "Not yet",
        ),
        firstLevel = "Level 1",
        newLevel = "New level",
    )

    val grundschule: GradeScale = scaleOf("grundschule", "1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.23, "6" to 0.01)

    val kmkNames: List<String> = listOf(
        "15 (1+)", "14 (1)", "13 (1-)", "12 (2+)", "11 (2)", "10 (2-)", "9 (3+)", "8 (3)",
        "7 (3-)", "6 (4+)", "5 (4)", "4 (4-)", "3 (5+)", "2 (5)", "1 (5-)", "0 (6)",
    )

    val kmk: GradeScale = scaleOf(
        "kmk",
        *kmkNames.zip(listOf(0.95, 0.9, 0.85, 0.8, 0.75, 0.7, 0.65, 0.6, 0.55, 0.5, 0.45, 0.4, 0.33, 0.27, 0.2, 0.01)).toTypedArray(),
    )

    val sep: GradeScale = scaleOf(
        "sep",
        *(10 downTo 1).map { grade -> "$grade - X (Name)" to grade / 10.0 }.toTypedArray(),
    )

    /** Exactly Levels.AUTO_CUSTOM_GRADE_THRESHOLD grades. */
    val sevenGrades: GradeScale = scaleOf("seven", *(7 downTo 1).map { grade -> "$grade" to (grade - 1) / 7.0 }.toTypedArray())

    /** Excellent / Good / Basic / Not yet (ids e, g, b, n), then "L5"…, at the given starts in whole percents. */
    fun levels(vararg starts: Int): PersistentList<CustomLevel> {
        val labels = listOf("Excellent", "Good", "Basic", "Not yet")
        return starts.mapIndexed { index, start ->
            val name = labels.getOrElse(index) { "L${index + 1}" }
            CustomLevel(
                id = name.lowercase().take(1) + if (index >= labels.size) "$index" else "",
                name = name,
                startPercent = start / 100.0,
            )
        }.toPersistentList()
    }

    fun List<CustomLevel>.starts(): List<Int> = map { (it.startPercent * 100).roundToInt() }

    private fun scaleOf(id: String, vararg grades: Pair<String, Double>): GradeScale = GradeScale(
        id = id,
        gradeScaleName = "Scale $id",
        totalPoints = 100.0,
        grades = grades.map { (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = id, nameOfScale = id, uuid = "$id-$name")
        }.toPersistentList(),
    )
}
