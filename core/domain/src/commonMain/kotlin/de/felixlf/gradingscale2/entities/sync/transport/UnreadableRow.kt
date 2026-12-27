package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.DecodeProblem

/** A row whose envelope cannot be read, so there is no [de.felixlf.gradingscale2.entities.sync.ServerRow] for it. */
data class UnreadableRow(
    val rowKey: String,
    val problem: DecodeProblem,
)
