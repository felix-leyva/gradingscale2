package de.felixlf.gradingscale2.entities.features.rubric.wizard

/** [isManyGrades] = Levels.defaultModeIsCustom: switches to the board's "group them into fewer levels" texts. */
internal data class GradeScaleSummary(
    val gradeCount: Int,
    val best: LevelLabel?,
    val worst: LevelLabel?,
    val isManyGrades: Boolean,
) {
    data class LevelLabel(
        val name: String,
        val startPercent: Int,
        val endPercent: Int,
    )
}
