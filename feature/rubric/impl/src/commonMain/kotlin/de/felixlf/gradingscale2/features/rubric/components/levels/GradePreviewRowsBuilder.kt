package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * "Where each grade lands" (desktop aside). Uses the design's overlap rule on whole percents and [LevelBounds], so
 * rows with an error still take part and an out-of-order (empty) level never claims a grade, as in the design.
 */
internal object GradePreviewRowsBuilder {
    fun build(
        gradeLevels: ImmutableList<RubricLevel>,
        mode: LevelModeChoice,
        levels: ImmutableList<CustomLevel>,
        bounds: ImmutableList<LevelBounds>,
    ): ImmutableList<GradePreviewRow> = GradeLevelRowsBuilder.build(gradeLevels).map { grade ->
        when (mode) {
            LevelModeChoice.OnePerGrade -> GradePreviewRow(
                gradeName = grade.name,
                startPercent = grade.startPercent,
                endPercent = grade.endPercent,
                levelNames = persistentListOf(),
                firstRampIndex = null,
                isOwnLevel = true,
            )
            LevelModeChoice.Custom -> customRow(grade, levels, bounds)
        }
    }.toImmutableList()

    private fun customRow(grade: GradeLevelRow, levels: ImmutableList<CustomLevel>, bounds: ImmutableList<LevelBounds>): GradePreviewRow {
        val hits = bounds.indices.filter { index -> bounds[index].overlaps(grade) }
        return GradePreviewRow(
            gradeName = grade.name,
            startPercent = grade.startPercent,
            endPercent = grade.endPercent,
            levelNames = hits.map { levels[it].name }.toImmutableList(),
            firstRampIndex = hits.firstOrNull(),
            isOwnLevel = false,
        )
    }

    private fun LevelBounds.overlaps(grade: GradeLevelRow): Boolean =
        !isEmpty && grade.startPercent <= end && grade.endPercent >= start
}
