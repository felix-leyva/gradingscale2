package de.felixlf.gradingscale2.spike.s0

import kotlinx.serialization.Serializable

/** One thing seen on a stream, with the milliseconds since the request started. */
@Serializable
data class Observation(val millis: Long, val what: String, val detail: String = "") {
    override fun toString() = "+${millis}ms $what ${detail.take(160)}"
}
