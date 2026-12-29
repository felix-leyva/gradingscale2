package de.felixlf.gradingscale2.entities.sync.transport

/**
 * The last batch of a device that the server committed, the only proof that it arrived (§4.2). [batch] is its id, or that of a
 * burn; null only if an earlier app version burnt a number before any batch arrived. [epoch] is null after a burn from the time
 * before the account had one.
 */
data class SyncAck(
    val seq: Long,
    val batch: String?,
    val at: Long,
    val epoch: Long?,
)
