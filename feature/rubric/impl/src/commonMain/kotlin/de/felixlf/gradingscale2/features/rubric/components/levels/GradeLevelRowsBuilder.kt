package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/** Read-only grade rows for one-per-grade mode and the split grades named in custom-level notes. */
internal object GradeLevelRowsBuilder {
    private const val PERCENT = 100

    fun build(gradeLevels: ImmutableList<RubricLevel>): ImmutableList<GradeLevelRow> = gradeLevels.map { level ->
        GradeLevelRow(
            key = level.key,
            name = level.name,
            badge = gradeBadgeText(level.name),
            startPercent = (level.startPercent * PERCENT).roundToInt(),
            endPercent = (level.endPercent * PERCENT).roundToInt(),
        )
    }.toImmutableList()
}
