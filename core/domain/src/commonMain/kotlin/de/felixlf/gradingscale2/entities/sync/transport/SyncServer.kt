package de.felixlf.gradingscale2.entities.sync.transport

/** Where transports come from. Not a [SyncTransport] itself: there is one for each account and device. */
interface SyncServer {
    /** False without an address: then this build cannot sync. */
    val isConfigured: Boolean

    fun transport(uid: String, deviceId: String): SyncTransport
}
