package de.felixlf.gradingscale2.spike.s0

import kotlinx.serialization.Serializable

@Serializable
data class WebReport(val rows: List<Row>, val failed: List<String>)
