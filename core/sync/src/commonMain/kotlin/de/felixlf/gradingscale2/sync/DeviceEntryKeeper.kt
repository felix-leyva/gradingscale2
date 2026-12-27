package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * Keeps the names of the account's devices, for notices and for the list of devices, and the entry of this one. Nothing in here
 * may change what a round says: names are a comfort, and a change that arrived has arrived.
 */
internal class DeviceEntryKeeper(
    private val account: SyncPermit.Run,
    private val store: OwnStore,
    private val transport: SyncTransport,
    private val ownEntry: OwnDeviceEntry,
) {
    /** [devices] as this round has read them, so without the entry that is written here. */
    suspend fun keep(devices: List<AccountDevice>) {
        attempt("Keeping the names of the devices") { store.transaction { this.devices.replaceAll(devices) } }
        attempt("The entry of this device") { ownEntry.nextFor(account)?.let { transport.writeOwnDevice(it) } }
    }
}
