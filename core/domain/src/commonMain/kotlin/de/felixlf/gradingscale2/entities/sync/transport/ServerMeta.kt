package de.felixlf.gradingscale2.entities.sync.transport

/** `/users/{uid}/meta` as far as this device needs it: [ack] is its own, [epoch] and [lastWrite] are the account's. */
data class ServerMeta(
    val epoch: Long?,
    val lastWrite: Long?,
    val ack: SyncAck?,
)
