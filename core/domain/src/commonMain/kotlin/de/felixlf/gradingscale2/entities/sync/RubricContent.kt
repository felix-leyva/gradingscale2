package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * [body] is a [RubricBody] as one JSON string: the server drops empty lists and nulls and turns numeric keys into
 * arrays, and a string avoids all three. The other fields are columns of the row which editing the rubric never changes,
 * so they stay out of the body and of the merge.
 */
@Serializable
internal data class RubricContent(
    @SerialName("id") val id: String,
    @SerialName("body") val body: String,
    @SerialName("sortKey") val sortKey: Long,
    @SerialName("sourceShareId") val sourceShareId: String? = null,
)
