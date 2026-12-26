package de.felixlf.gradingscale2.spike.s0

import kotlinx.serialization.Serializable

@Serializable
data class AgentReport(val platform: String, val generation: Int, val what: String, val detail: String)
