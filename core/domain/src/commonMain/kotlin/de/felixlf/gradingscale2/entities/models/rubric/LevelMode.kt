package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.serialization.Serializable

/**
 * Defines how grading levels are derived for a rubric.
 */
@Serializable
sealed interface LevelMode {
    /**
     * Levels are the grading scale's grades, ordered best first.
     */
    @Serializable
    data object OnePerGrade : LevelMode

    /**
     * Teacher-defined levels, ordered best first, each starting at a percentage.
     */
    @Serializable
    data class Custom(
        @Serializable(with = PersistentListSerializer::class)
        val levels: PersistentList<CustomLevel>,
    ) : LevelMode
}
