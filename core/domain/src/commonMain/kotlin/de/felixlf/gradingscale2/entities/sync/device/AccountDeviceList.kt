package de.felixlf.gradingscale2.entities.sync.device

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * [own] apart: its [AccountDevice.lastSeen] can be old, so a single list gives no way to tell which entry is this device. It
 * is null until this device has its entry, one round after the first. [others] by last seen, newest first.
 */
data class AccountDeviceList(val own: AccountDevice?, val others: ImmutableList<AccountDevice>) {
    companion object {
        /** Without an account. */
        val Empty = AccountDeviceList(own = null, others = persistentListOf())
    }
}
