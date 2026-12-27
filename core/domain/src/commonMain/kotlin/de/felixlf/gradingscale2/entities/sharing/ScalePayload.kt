package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The payload of a shared grade scale. The `@SerialName`s of the payload classes are the server format: shares are never
 * rewritten, so a change which an older app would read wrongly raises [SharedType.payloadVersion].
 */
@Serializable
internal data class ScalePayload(
    @SerialName("gradeScale") val gradeScale: SharedScaleBody,
)
