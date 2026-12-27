package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import kotlinx.collections.immutable.ImmutableList

/**
 * `/users/{uid}/meta` as far as this device needs it: [ack] is its own, [epoch] and [lastWrite] are the account's, and
 * [devices] are all that have an entry, this one too.
 */
data class ServerMeta(
    val epoch: Long?,
    val lastWrite: Long?,
    val ack: SyncAck?,
    val devices: ImmutableList<AccountDevice>,
)
