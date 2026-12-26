package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.serialization.Serializable

/**
 * The stored `LevelMode`, with any [type] string. The serial names are written out: they are the frozen legacy format
 * and must not follow a later rename of the model.
 */
@Serializable
internal data class LegacyLevelMode(
    val type: String,
    val levels: List<CustomLevel> = emptyList(),
) {
    companion object {
        const val ONE_PER_GRADE = "de.felixlf.gradingscale2.entities.models.rubric.LevelMode.OnePerGrade"
        const val CUSTOM = "de.felixlf.gradingscale2.entities.models.rubric.LevelMode.Custom"
    }
}
