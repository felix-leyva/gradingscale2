package de.felixlf.gradingscale2.entities.sync.transport

/** A request body which never changes again (§4.1). Not a data class: it holds pupil names, which toString() would print. */
class FrozenBatch(
    val id: String,
    val seq: Long,
    val body: String,
)
