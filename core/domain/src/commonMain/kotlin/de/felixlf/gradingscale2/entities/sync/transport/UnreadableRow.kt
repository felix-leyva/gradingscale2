package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.DecodeProblem
import kotlinx.serialization.json.JsonElement

/**
 * A row whose envelope cannot be read, so there is no [de.felixlf.gradingscale2.entities.sync.ServerRow] for it.
 * Not a data class: [source] holds names, which toString() would print.
 */
class UnreadableRow(
    val rowKey: String,
    val problem: DecodeProblem,
    /** Read on its own, because the rest of the envelope is broken. Null if there is no whole number: then nobody can say whether the row is new. */
    val rev: Long?,
    val source: JsonElement,
)
