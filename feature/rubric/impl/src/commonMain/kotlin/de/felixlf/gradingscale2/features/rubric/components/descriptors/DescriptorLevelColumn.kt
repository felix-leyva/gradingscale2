package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlin.math.roundToInt

/**
 * One level column (desktop) or field (phone sheet).
 *
 * Ranges are whole percents because one-per-grade levels are already quantised to them (spec §6); `roundToInt`
 * absorbs the one-ulp ends of custom levels such as `0.27999999999999997`.
 */
internal data class DescriptorLevelColumn(
    val levelKey: String,
    /** [RubricLevel.name]: the label and what grading shows for an empty cell. */
    val name: String,
    /** Grade mode: the grade name; custom mode: the 1-based position, as in the design's ramp squares. */
    val badge: String,
    /** Null in grade mode (primaryContainer circle), else the index for `rubricColors.levelRampColor`. */
    val rampIndex: Int?,
    val startPercent: Int,
    val endPercent: Int,
) {
    companion object {
        private const val PERCENT = 100

        /** A level backed by a grade is one-per-grade mode; custom levels carry no grade. */
        fun from(level: RubricLevel, index: Int): DescriptorLevelColumn {
            val isGradeLevel = level.grade != null
            return DescriptorLevelColumn(
                levelKey = level.key,
                name = level.name,
                badge = if (isGradeLevel) level.name else "${index + 1}",
                rampIndex = if (isGradeLevel) null else index,
                startPercent = (level.startPercent * PERCENT).roundToInt(),
                endPercent = (level.endPercent * PERCENT).roundToInt(),
            )
        }
    }
}
