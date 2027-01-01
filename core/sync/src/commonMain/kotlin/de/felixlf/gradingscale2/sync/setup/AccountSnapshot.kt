package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import kotlinx.collections.immutable.ImmutableList

/** What one look has read of the account [uid]. Not a data class: [content] holds names. */
internal class AccountSnapshot(
    val uid: String,
    val content: AccountContent,
    /** Server time of the last upload of any device. */
    val lastWrite: Long?,
    val devices: ImmutableList<AccountDevice>,
    /** The version of the terms for students' data, null if none was accepted. */
    val acceptedTerms: Int?,
)
