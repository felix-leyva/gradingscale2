package de.felixlf.gradingscale2.sync

import arrow.core.left
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.test.assertEquals

/** Knows one account and device, and reaches nobody. */
object OfflineSyncServer : SyncServer {
    override val isConfigured = true

    override fun transport(uid: String, deviceId: String): SyncTransport {
        assertEquals(listOf("a", "device-a"), listOf(uid, deviceId))
        return OfflineTransport
    }

    private object OfflineTransport : SyncTransport {
        override suspend fun push(batch: FrozenBatch) = PushOutcome.NotSent(TransportError.Unreachable)

        override suspend fun meta() = TransportError.Unreachable.left()

        override suspend fun config() = TransportError.Unreachable.left()

        override suspend fun isAccountDeleting() = TransportError.Unreachable.left()

        override suspend fun pull(since: Long, until: Long, limit: Int) = TransportError.Unreachable.left()

        override suspend fun writeOwnDevice(device: DeviceDescription) = TransportError.Unreachable.left()

        override suspend fun removeOwnDevice() = TransportError.Unreachable.left()

        override suspend fun acceptTerms(version: Int) = TransportError.Unreachable.left()

        override fun doorbell(): Flow<DoorbellSignal> = MutableSharedFlow()
    }
}
