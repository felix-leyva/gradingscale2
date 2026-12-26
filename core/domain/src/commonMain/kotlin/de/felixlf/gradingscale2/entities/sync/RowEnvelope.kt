package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class RowEnvelope(
    @SerialName("c") val collection: String,
    @SerialName("s") val schema: Int,
    @SerialName("rev") val rev: Long,
    @SerialName("updatedAt") val updatedAt: Long,
    @SerialName("by") val by: String,
    @SerialName("deletedAt") val deletedAt: Long? = null,
    @SerialName("v") val content: JsonElement? = null,
)
