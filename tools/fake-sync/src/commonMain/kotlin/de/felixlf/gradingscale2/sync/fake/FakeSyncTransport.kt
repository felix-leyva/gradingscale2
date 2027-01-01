package de.felixlf.gradingscale2.sync.fake

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.DeviceEntryEncoder
import de.felixlf.gradingscale2.entities.sync.StudentDataTermsEncoder
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PullPager
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerAnswers
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.sync.transport.syncToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/** [SyncTransport] against a [FakeSyncServer], with the token checks and outcomes of the real one. */
class FakeSyncTransport(
    private val server: FakeSyncServer,
    private val uid: String,
    private val deviceId: String,
    private val accounts: AccountService,
    val network: FakeNetwork,
) : SyncTransport {
    init {
        requireSyncDeviceId(deviceId)
    }

    override suspend fun push(batch: FrozenBatch): PushOutcome {
        val token = accounts.syncToken(uid).getOrElse { return PushOutcome.NotSent(it) }
        val status = network.exchange { server.patchUser(uid, token.value, batch.body) }
        return when (status) {
            null -> PushOutcome.Unclear
            in 200..299 -> PushOutcome.Committed
            else -> PushOutcome.Refused
        }
    }

    override suspend fun meta(): Either<TransportError, ServerMeta> = either {
        ServerAnswers.meta(ask { server.meta(uid, it) }.bind(), deviceId).bind()
    }

    override suspend fun config(): Either<TransportError, ServerSyncConfig> = either {
        ServerAnswers.config(ask { server.config(it) }.bind()).bind()
    }

    override suspend fun isAccountDeleting(): Either<TransportError, Boolean> = either {
        ServerAnswers.isAccountDeleting(ask { server.accountState(uid, it) }.bind()).bind()
    }

    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> =
        PullPager.page(limit) { asked -> ask { server.rows(uid, it, since, until, asked) } }

    override suspend fun writeOwnDevice(device: DeviceDescription): Either<TransportError, Unit> =
        patch(DeviceEntryEncoder.body(deviceId, device))

    override suspend fun removeOwnDevice(): Either<TransportError, Unit> = patch(DeviceEntryEncoder.removal(deviceId))

    override suspend fun acceptTerms(version: Int): Either<TransportError, Unit> = patch(StudentDataTermsEncoder.body(version))

    /** Like the real one it never completes: without a stream it reports [DoorbellSignal.Lost] and tries again. */
    override fun doorbell(): Flow<DoorbellSignal> = flow {
        while (true) {
            if (connect() == 200) emitAll(connectedSignals())
            emit(DoorbellSignal.Lost)
            delay(RECONNECT_MS)
        }
    }

    private suspend fun patch(body: String): Either<TransportError, Unit> =
        ask { FakeAnswer(server.patchUser(uid, it, body), JsonNull) }.map { }

    private suspend fun connect(): Int? {
        val token = accounts.syncToken(uid).getOrNull() ?: return null
        return network.exchange { server.meta(uid, token.value).status }
    }

    private fun connectedSignals(): Flow<DoorbellSignal> =
        combine(server.lastWrites(uid), network.isOnline) { lastWrite, isOnline -> lastWrite to isOnline }
            .distinctUntilChanged()
            .map { (_, isOnline) -> if (isOnline) DoorbellSignal.Rang else DoorbellSignal.Lost }

    private suspend fun ask(request: (idToken: String) -> FakeAnswer): Either<TransportError, JsonElement> = either {
        val token = accounts.syncToken(uid).bind()
        val answer = network.exchange { request(token.value) } ?: raise(TransportError.Unreachable)
        if (answer.status != 200) raise(TransportError.Refused)
        answer.body
    }

    private companion object {
        const val RECONNECT_MS = 2_000L
    }
}
