package de.felixlf.gradingscale2.entities.sync.device

import kotlinx.coroutines.flow.Flow

/** The devices of the account, as the last sync round read them. For the list of #121; it asks no server. */
interface AccountDevices {
    /**
     * Emits the present list at once, and again only if it differs. [AccountDeviceList.Empty] without an account. This device
     * gets its entry one round after the first upload of it, and its [AccountDevice.lastSeen] can be old: say "this device"
     * instead of a time.
     */
    fun observe(): Flow<AccountDeviceList>
}
