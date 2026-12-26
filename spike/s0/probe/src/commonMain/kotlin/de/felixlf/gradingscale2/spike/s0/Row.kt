package de.felixlf.gradingscale2.spike.s0

import kotlinx.serialization.Serializable

/** The result of one scenario with one client setting. */
@Serializable
data class Row(val scenario: String, val settings: String, val passed: Boolean, val log: List<Observation>) {
    override fun toString() =
        "S0 ${if (passed) "PASS" else "FAIL"} $scenario [$settings] ${log.joinToString(" | ")}"
}
