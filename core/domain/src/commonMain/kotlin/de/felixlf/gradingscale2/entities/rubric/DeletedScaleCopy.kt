package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.abs
import kotlin.math.round

/** What the copy of a deleted scale's levels (Rubric.deletedScaleLevels) tells about the thresholds it was made from. */
internal object DeletedScaleCopy {
    /** `0.29 * 100` is not 29, so whole percents are recognised with a tolerance. */
    private const val TOLERANCE = 1e-9

    /** False for a copy that no scale can be made from. */
    fun isValid(copy: ImmutableList<CustomLevel>): Boolean =
        copy.isNotEmpty() &&
            copy.all { it.id.isNotBlank() && it.startPercent in 0.0..1.0 } &&
            copy.distinctBy { it.id }.size == copy.size

    /**
     * True if the starts are surely the thresholds of the scale: versions before #328 stored whole percents with the lowest at
     * 0. A new copy of a scale with such limits looks the same, so false says nothing more than "may be rounded".
     */
    fun isExact(copy: ImmutableList<CustomLevel>): Boolean =
        copy.minOf { it.startPercent } > TOLERANCE || copy.any { hasFractionOfPercent(it.startPercent) }

    /** Whether [rounded] is what a version before #328 stored of a scale with the levels [exact]. */
    fun isRoundingOf(rounded: ImmutableList<CustomLevel>, exact: ImmutableList<CustomLevel>): Boolean =
        isSame(Levels.withWholePercents(rounded), Levels.withWholePercents(exact))

    private fun isSame(copy: ImmutableList<CustomLevel>, other: ImmutableList<CustomLevel>): Boolean =
        copy.size == other.size && copy.zip(other).all { (level, otherLevel) ->
            level.id == otherLevel.id &&
                level.name == otherLevel.name &&
                abs(level.startPercent - otherLevel.startPercent) < TOLERANCE
        }

    private fun hasFractionOfPercent(start: Double): Boolean = abs(start - round(start * 100) / 100) > TOLERANCE
}
