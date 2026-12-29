package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

/**
 * The keys a stored grade of [Rubric] can point to; [scale] is null if it is not stored. The copy of a deleted scale counts
 * then, so that a rubric whose scale an earlier pull deleted still knows what it loses.
 */
internal object RubricLevelKeys {
    fun of(rubric: Rubric, scale: GradeScale?): ImmutableSet<String> {
        val keys = if (scale != null) Levels.forRubric(rubric, scale).map { it.key } else keysWithoutScale(rubric)
        return keys.toImmutableSet()
    }

    private fun keysWithoutScale(rubric: Rubric): List<String> = when (val mode = rubric.levelMode) {
        is LevelMode.Custom -> mode.levels.map { it.id }
        LevelMode.OnePerGrade -> rubric.deletedScaleLevels.map { it.id }
    }
}
