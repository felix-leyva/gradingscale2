package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class DescriptorBody(
    @SerialName("criterionId") val criterionId: String,
    @SerialName("levelKey") val levelKey: String,
    @SerialName("text") val text: String,
)
