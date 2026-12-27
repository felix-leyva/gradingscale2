package de.felixlf.gradingscale2.entities.sync.transport

/**
 * The last batch of a device that the server committed, the only proof that it arrived (§4.2). [batch] is null when
 * the device has only burnt numbers so far, and [epoch] when it did so before the account had one.
 */
data class SyncAck(
    val seq: Long,
    val batch: String?,
    val at: Long,
    val epoch: Long?,
)
