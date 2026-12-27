package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice

/** `sync_device`, as the engine writes it. The screens read it through `AccountDevices`, and notices look up names in it. */
interface KnownDevices {
    /**
     * [devices] are all that the account has. Writes nothing if only the time of this device differs: it changes with every
     * upload from here, and the database reports each write to its readers.
     */
    suspend fun replaceAll(devices: List<AccountDevice>)
}
