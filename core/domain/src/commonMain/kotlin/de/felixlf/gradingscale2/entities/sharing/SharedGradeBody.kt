package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SharedGradeBody(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("percentage") val percentage: Double,
)
