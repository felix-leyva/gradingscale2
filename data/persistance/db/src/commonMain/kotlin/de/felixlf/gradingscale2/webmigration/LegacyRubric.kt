package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.serialization.Serializable

/** [de.felixlf.gradingscale2.entities.models.rubric.Rubric] as stored, without its `require`s and with its defaults. */
@Serializable
internal data class LegacyRubric(
    val id: String,
    val name: String,
    val subject: String? = null,
    val gradeScaleId: String,
    val levelMode: LegacyLevelMode = LegacyLevelMode(type = LegacyLevelMode.ONE_PER_GRADE),
    val criteria: List<LegacyCriterion>,
    val descriptors: List<Descriptor> = emptyList(),
    val isDraft: Boolean = false,
    val deletedScaleLevels: List<CustomLevel> = emptyList(),
) {
    /** The `custom_level` rows, chosen as RubricSyncExecutor chooses them; unknown level modes keep their levels too. */
    fun storedLevels(): List<CustomLevel> =
        if (levelMode.type == LegacyLevelMode.ONE_PER_GRADE) deletedScaleLevels else levelMode.levels

    fun withStoredLevels(levels: List<CustomLevel>): LegacyRubric =
        if (levelMode.type == LegacyLevelMode.ONE_PER_GRADE) {
            copy(deletedScaleLevels = levels)
        } else {
            copy(levelMode = levelMode.copy(levels = levels))
        }
}
