package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

internal object ReviewSummaryBuilder {
    private const val PERCENT = 100

    /** [levels] are the active levels; [isGradeMode] decides between "One level per grade" and the custom list. */
    fun build(
        name: String,
        subject: String?,
        scaleName: String,
        criteria: ImmutableList<Criterion>,
        levels: ImmutableList<RubricLevel>,
        isGradeMode: Boolean,
    ): ReviewSummary = ReviewSummary(
        name = name,
        subject = subject?.takeUnless { it.isBlank() },
        scaleName = scaleName,
        mainCount = criteria.size,
        leafCount = criteria.leaves().size,
        levelCount = levels.size,
        customLevels = if (isGradeMode) {
            null
        } else {
            levels.map { level ->
                GradeScaleSummary.LevelLabel(
                    name = level.name,
                    startPercent = (level.startPercent * PERCENT).roundToInt(),
                    endPercent = (level.endPercent * PERCENT).roundToInt(),
                )
            }.toImmutableList()
        },
    )
}
