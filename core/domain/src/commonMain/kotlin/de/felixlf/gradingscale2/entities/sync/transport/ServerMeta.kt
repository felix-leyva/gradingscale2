package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import kotlinx.collections.immutable.ImmutableList

/**
 * `/users/{uid}/meta` as far as this device needs it: [ack] is its own, [epoch] and [lastWrite] are the account's, and
 * [devices] are all that have an entry, this one too. [acceptedTerms] is the version of the terms for students' data that the
 * account has accepted: null if it accepted none or if the record cannot be read.
 */
data class ServerMeta(
    val epoch: Long?,
    val lastWrite: Long?,
    val ack: SyncAck?,
    val devices: ImmutableList<AccountDevice>,
    val acceptedTerms: Int?,
)
