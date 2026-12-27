package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** [serverTime] is the `Date` header in milliseconds, where the platform shows it. */
internal class SharedResponse(
    val status: HttpStatusCode,
    private val body: String,
    val serverTime: Long?,
) {
    val isSuccess: Boolean = status.isSuccess()

    /** An answer which says nothing about whether the request would be accepted another time. */
    val isTransient: Boolean =
        status == HttpStatusCode.RequestTimeout || status == HttpStatusCode.TooManyRequests || status.value >= 500

    fun error(): SharingError = if (isTransient) SharingError.Unreachable else SharingError.Rejected

    fun json(): JsonElement? = try {
        Json.parseToJsonElement(body)
    } catch (_: SerializationException) {
        null
    }
}
