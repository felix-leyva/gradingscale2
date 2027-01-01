package de.felixlf.gradingscale2.db

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Runs [before] and [after] around each request of a round, by its name. What they throw stops the worker there. */
internal class StoppableTransport(
    private val delegate: SyncTransport,
    var before: suspend (request: String) -> Unit = {},
    var after: suspend (request: String) -> Unit = {},
) : SyncTransport by delegate {
    /** Batches with rows. */
    val sent = mutableListOf<FrozenBatch>()
    val burns = mutableListOf<FrozenBatch>()

    /** Of [sent], in the same order. */
    val outcomes = mutableListOf<PushOutcome>()

    override suspend fun push(batch: FrozenBatch): PushOutcome = around(PUSH) {
        val isBurn = batch.id.startsWith("burn-")
        (if (isBurn) burns else sent) += batch
        delegate.push(batch).also { if (!isBurn) outcomes += it }
    }

    override suspend fun meta(): Either<TransportError, ServerMeta> = around(META) { delegate.meta() }

    override suspend fun config(): Either<TransportError, ServerSyncConfig> = around(CONFIG) { delegate.config() }

    override suspend fun isAccountDeleting(): Either<TransportError, Boolean> = around(ACCOUNT) { delegate.isAccountDeleting() }

    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> =
        around(PULL) { delegate.pull(since, until, limit) }

    override suspend fun writeOwnDevice(device: DeviceDescription): Either<TransportError, Unit> =
        around(DEVICE) { delegate.writeOwnDevice(device) }

    override suspend fun removeOwnDevice(): Either<TransportError, Unit> = around(DEVICE_REMOVAL) { delegate.removeOwnDevice() }

    override suspend fun acceptTerms(version: Int): Either<TransportError, Unit> = around(TERMS) { delegate.acceptTerms(version) }

    private suspend fun <T> around(name: String, request: suspend () -> T): T {
        before(name)
        return request().also { after(name) }
    }

    /** Runs [action] once, after the next request with this name. */
    fun afterNext(request: String, action: suspend () -> Unit) {
        after = {
            if (it == request) {
                after = {}
                action()
            }
        }
    }

    /** Runs [action] once, before the next request with this name. */
    fun beforeNext(request: String, action: suspend () -> Unit) {
        before = {
            if (it == request) {
                before = {}
                action()
            }
        }
    }

    companion object {
        const val PUSH = "push"
        const val META = "meta"
        const val CONFIG = "config"
        const val PULL = "pull"
        const val ACCOUNT = "account"
        const val DEVICE = "device"
        const val DEVICE_REMOVAL = "deviceRemoval"
        const val TERMS = "terms"
    }
}
