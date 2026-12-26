package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class LevelBody(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("startPercent") val startPercent: Double,
)
