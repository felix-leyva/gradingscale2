package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * [body] is a [RubricBody] as one JSON string: the server drops empty lists and nulls and turns numeric keys into
 * arrays, and a string avoids all three.
 */
@Serializable
internal data class RubricContent(
    @SerialName("id") val id: String,
    @SerialName("body") val body: String,
)
