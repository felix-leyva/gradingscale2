package de.felixlf.gradingscale2.db

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Runs [before] and [after] around each request of a push, by its name. What they throw stops the worker there. */
internal class StoppableTransport(
    private val delegate: SyncTransport,
    var before: suspend (request: String) -> Unit = {},
    var after: suspend (request: String) -> Unit = {},
) : SyncTransport by delegate {
    val sent = mutableListOf<FrozenBatch>()

    override suspend fun push(batch: FrozenBatch): PushOutcome = around(PUSH) {
        sent += batch
        delegate.push(batch)
    }

    override suspend fun meta(): Either<TransportError, ServerMeta> = around(META) { delegate.meta() }

    override suspend fun config(): Either<TransportError, ServerSyncConfig> = around(CONFIG) { delegate.config() }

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
    }
}
