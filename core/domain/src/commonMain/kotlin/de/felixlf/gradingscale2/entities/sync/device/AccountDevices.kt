package de.felixlf.gradingscale2.entities.sync.device

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** The devices of the account, as the last sync round read them. For the list of #121; it asks no server. */
interface AccountDevices {
    /**
     * This device first, then the last seen. Emits the present list at once, and again only if it differs. Empty without an
     * account. This device joins it one round after its first entry, and its own [AccountDevice.lastSeen] can be old: say "this
     * device" instead of a time.
     */
    fun observe(): Flow<ImmutableList<AccountDevice>>
}
