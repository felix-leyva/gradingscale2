package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SharedScaleBody(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("totalPoints") val totalPoints: Double,
    @SerialName("grades") val grades: List<SharedGradeBody>,
)
