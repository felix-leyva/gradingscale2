package de.felixlf.gradingscale2.spike.s0

import kotlinx.serialization.Serializable

@Serializable
data class AgentInstruction(val generation: Int = 0, val url: String? = null, val stop: Boolean = false)
