package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.sync.RubricBody
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The payload of a shared rubric, see [ScalePayload]. [rubric] is the synced rubric body, so a change to that body also
 * raises the version of [SharedType.Rubrics].
 */
@Serializable
internal data class RubricPayload(
    @SerialName("rubricId") val rubricId: String,
    @SerialName("rubric") val rubric: RubricBody,
    @SerialName("gradeScale") val gradeScale: SharedScaleBody,
    @SerialName("gradeScaleShareId") val gradeScaleShareId: String? = null,
)
