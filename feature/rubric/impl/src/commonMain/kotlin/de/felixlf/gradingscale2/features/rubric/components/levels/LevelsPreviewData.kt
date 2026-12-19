package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelPresetLabel
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList

/** Real shipped scales (grade_in_scale.json) and the design's states for the levels previews. */
internal object LevelsPreviewData {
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

    val grundschule: GradeScale = scaleOf(
        "Germany · Grundschule",
        "1" to 0.92,
        "2" to 0.81,
        "3" to 0.67,
        "4" to 0.5,
        "5" to 0.23,
        "6" to 0.01,
    )

    val kmk: GradeScale = scaleOf(
        "KMK-Standard Oberstufe und Abiturprüfungen",
        "15 (1+)" to 0.95, "14 (1)" to 0.9, "13 (1-)" to 0.85, "12 (2+)" to 0.8, "11 (2)" to 0.75, "10 (2-)" to 0.7,
        "9 (3+)" to 0.65, "8 (3)" to 0.6, "7 (3-)" to 0.55, "6 (4+)" to 0.5, "5 (4)" to 0.45, "4 (4-)" to 0.4,
        "3 (5+)" to 0.33, "2 (5)" to 0.27, "1 (5-)" to 0.2, "0 (6)" to 0.01,
    )

    val sep: GradeScale = scaleOf(
        "Mexico · SEP",
        "10 - IV (Sobresaliente)" to 1.0, "9 - III (Satisfactorio)" to 0.9, "8 - III (Satisfactorio)" to 0.8,
        "7 - II (Básico)" to 0.7, "6 - II (Básico)" to 0.6, "5 - I (Insuficiente)" to 0.5, "4 - I (Insuficiente)" to 0.4,
        "3 - I (Insuficiente)" to 0.3, "2 - I (Insuficiente)" to 0.2, "1 - I (Insuficiente)" to 0.1,
    )

    /** 51 grades "1,0" … "6.0": the longest shipped one-per-grade list. */
    val ihk: GradeScale = scaleOf(
        "Germany · IHK",
        *listOf(
            100, 98, 96, 94, 92, 91, 90, 89, 88, 87, 85, 84, 83, 82, 81, 80, 79, 77, 76, 74, 73, 71, 70, 68, 67, 66, 64, 62, 61,
            59, 57, 55, 54, 52, 50, 49, 47, 45, 43, 41, 38, 36, 34, 32, 30, 29, 23, 17, 12, 6,
        ).mapIndexed { index, percent -> "${1 + index / 10},${index % 10}" to percent / 100.0 }.plus("6.0" to 0.05).toTypedArray(),
    )

    val grundschuleGrade: LevelsStepModel = model(grundschule, LevelsDraft())
    val kmkGradeWithHint: LevelsStepModel = model(kmk, LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade))
    val kmkEmpty: LevelsStepModel = model(kmk, LevelsDraft.StartEmpty)
    val kmkPreset: LevelsStepModel = model(kmk, LevelsDraft())
    val grundschuleSplit: LevelsStepModel = model(grundschule, customDraft(70, 50, 23, 0))
    val grundschuleInvalid: LevelsStepModel = model(grundschule, customDraft(81, 85, 30, 0))

    /** Row 2 typed above 100 %, so the error, the "120" input and the wrap are visible together. */
    val grundschuleExceeds: LevelsStepModel = model(grundschule, customDraft(81, 120, 30, 0))
    val oneLevel: LevelsStepModel =
        model(kmk, LevelsDraft(LevelModeChoice.Custom, listOf(CustomLevel("one", "Level 1", 0.0)).toPersistentList()))
    val sepGrade: LevelsStepModel = model(sep, LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade))
    val sepPreset: LevelsStepModel = model(sep, LevelsDraft(modeChoice = LevelModeChoice.Custom))
    val ihkGrade: LevelsStepModel = model(ihk, LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade))

    /** Excellent / Good / Basic / Not yet at the given starts (whole percents). */
    fun customDraft(vararg starts: Int): LevelsDraft = LevelsDraft(
        modeChoice = LevelModeChoice.Custom,
        customLevels = starts.zip(listOf("Excellent", "Good", "Basic", "Not yet")) { start, name ->
            CustomLevel(id = name, name = name, startPercent = start / 100.0)
        }.toPersistentList(),
    )

    private fun model(scale: GradeScale, draft: LevelsDraft): LevelsStepModel = LevelsStepModelBuilder.build(scale, draft, names)

    private fun scaleOf(name: String, vararg grades: Pair<String, Double>): GradeScale = GradeScale(
        id = name,
        gradeScaleName = name,
        totalPoints = 100.0,
        grades = grades.map { (gradeName, percentage) ->
            Grade(namedGrade = gradeName, percentage = percentage, idOfGradeScale = name, nameOfScale = name, uuid = "$name-$gradeName")
        }.toPersistentList(),
    )
}
