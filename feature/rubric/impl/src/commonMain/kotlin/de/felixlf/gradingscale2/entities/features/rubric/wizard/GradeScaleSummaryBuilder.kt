package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlin.math.roundToInt

internal object GradeScaleSummaryBuilder {
    private const val PERCENT = 100

    /** Whole percents from Levels.forGradeScale, so the help line matches the levels step and descriptor headers. */
    fun build(gradeScale: GradeScale): GradeScaleSummary {
        val levels = Levels.forGradeScale(gradeScale)
        return GradeScaleSummary(
            gradeCount = levels.size,
            best = levels.firstOrNull()?.let(::labelOf),
            worst = levels.lastOrNull()?.let(::labelOf),
            isManyGrades = Levels.defaultModeIsCustom(gradeScale),
        )
    }

    private fun labelOf(level: RubricLevel) = GradeScaleSummary.LevelLabel(
        name = level.name,
        startPercent = (level.startPercent * PERCENT).roundToInt(),
        endPercent = (level.endPercent * PERCENT).roundToInt(),
    )
}
