package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.CustomLevelValidationItem
import de.felixlf.gradingscale2.entities.rubric.CustomLevelsValidationResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/** Editable rows from 04's validation result: errors and coverage are reported there, never recomputed here. */
internal object CustomLevelRowsBuilder {
    private const val PERCENT = 100

    fun build(levels: ImmutableList<CustomLevel>, validation: CustomLevelsValidationResult): ImmutableList<CustomLevelRow> =
        validation.items.map { item -> rowOf(item, isLast = item.index == levels.lastIndex) }.toImmutableList()

    private fun rowOf(item: CustomLevelValidationItem, isLast: Boolean): CustomLevelRow = CustomLevelRow(
        id = item.level.id,
        number = item.index + 1,
        rampIndex = item.index,
        name = item.level.name,
        startInput = item.startPercent.toWholePercent(),
        isLast = isLast,
        rangeStart = item.startPercent.coerceIn(0.0, 1.0).toWholePercent(),
        rangeEnd = item.endPercent.toWholePercent(),
        error = item.error,
        fullyCoveredGradeNames = item.fullyCoveredGrades.map { it.name }.toImmutableList(),
        splitGrades = GradeLevelRowsBuilder.build(item.splitGrades),
    )

    private fun Double.toWholePercent(): Int = (this * PERCENT).roundToInt()
}
