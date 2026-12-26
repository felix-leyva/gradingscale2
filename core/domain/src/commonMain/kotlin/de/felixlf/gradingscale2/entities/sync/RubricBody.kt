package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Server format of a rubric. An older app drops fields it does not know when it writes the string back, so any change
 * here raises the schema of [SyncCollectionType.Rubrics].
 *
 * [levels] are the custom levels, or for one-per-grade those of the deleted scale, like the `custom_level` table.
 */
@Serializable
internal data class RubricBody(
    @SerialName("name") val name: String,
    @SerialName("subject") val subject: String? = null,
    @SerialName("gradeScaleId") val gradeScaleId: String,
    @SerialName("levelMode") val levelMode: String,
    @SerialName("levels") val levels: List<LevelBody>,
    @SerialName("criteria") val criteria: List<CriterionBody>,
    @SerialName("descriptors") val descriptors: List<DescriptorBody>,
    @SerialName("isDraft") val isDraft: Boolean,
)
