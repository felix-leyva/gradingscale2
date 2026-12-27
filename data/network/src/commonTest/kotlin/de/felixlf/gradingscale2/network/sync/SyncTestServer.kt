package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import kotlinx.serialization.json.JsonElement

/** A server the contract runs against, with the network between it and the devices and an admin's view of its data. */
interface SyncTestServer {
    fun transport(uid: String, deviceId: String, accounts: AccountService): SyncTransport

    fun deletion(accounts: AccountService): AccountDeletionServer

    /** Requests which left a device, also those which never arrived. */
    val requestCount: Int

    fun loseNextAnswer()

    fun dropNextRequest()

    fun holdNextRequest()

    suspend fun deliverHeld()

    /** Past the rules. */
    suspend fun write(path: String, value: JsonElement)

    suspend fun read(path: String): JsonElement
}
