package de.felixlf.gradingscale2.db.convergence

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * The bad line of one device, over any transport. Every method is written out instead of delegated, so that a new one cannot
 * slip past [isOffline]. Without an answer a push is `Unclear` and a read `Unreachable`, as with the real one.
 */
internal class UnreliableTransport(delegate: SyncTransport) : SyncTransport {
    /** A new one with a new device id. What is held was sent before that and still arrives. */
    var delegate: SyncTransport = delegate

    var isOffline = false

    /** Rows per page instead of what the engine asks for. */
    var pageLimit: Int? = null

    /** Runs after a page has left the server and before it is here. */
    var onPage: suspend (isLast: Boolean) -> Unit = {}

    /** What took effect since [disarm]. */
    val effects = mutableSetOf<Fault>()
    private val held = mutableListOf<FrozenBatch>()
    private var holdsNextPush = false
    private var armed: Fault? = null
    private var requestsBeforeFault = 0

    val hasHeldCopies: Boolean get() = held.isNotEmpty()

    /** [fault] hits one request, after [requestsBefore] others. */
    fun arm(fault: Fault, requestsBefore: Int = 0) {
        armed = fault
        requestsBeforeFault = requestsBefore
    }

    /** The next push gets no answer and arrives only with [deliverHeld]. */
    fun holdNextPush() {
        holdsNextPush = true
    }

    /** All that is still held arrives. The answers reach nobody. */
    suspend fun deliverHeld(): List<PushOutcome> {
        val late = held.toList()
        held.clear()
        return late.map { delegate.push(it) }
    }

    /** From now on the line is good. What is held stays so. */
    fun disarm() {
        isOffline = false
        pageLimit = null
        onPage = {}
        holdsNextPush = false
        armed = null
        effects.clear()
    }

    override suspend fun push(batch: FrozenBatch): PushOutcome = exchange(noAnswer = PushOutcome.Unclear) {
        if (holdsNextPush) {
            holdsNextPush = false
            held += batch
            PushOutcome.Unclear
        } else {
            delegate.push(batch)
        }
    }

    override suspend fun meta(): Either<TransportError, ServerMeta> = read { delegate.meta() }

    override suspend fun config(): Either<TransportError, ServerSyncConfig> = read { delegate.config() }

    override suspend fun isAccountDeleting(): Either<TransportError, Boolean> = read { delegate.isAccountDeleting() }

    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> = read {
        delegate.pull(since, until, pageLimit ?: limit).onRight { page ->
            if (pageLimit != null && page.nextSince != null) effects += Fault.SMALL_PAGE
            onPage(page.nextSince == null)
        }
    }

    override suspend fun writeOwnDevice(device: DeviceDescription): Either<TransportError, Unit> =
        read { delegate.writeOwnDevice(device) }

    override suspend fun removeOwnDevice(): Either<TransportError, Unit> = read { delegate.removeOwnDevice() }

    override suspend fun acceptTerms(version: Int): Either<TransportError, Unit> = read { delegate.acceptTerms(version) }

    override fun doorbell(): Flow<DoorbellSignal> = flow {
        if (isOffline) emit(DoorbellSignal.Lost) else delegate.doorbell().collect { emit(it) }
    }

    private suspend fun <T> read(request: suspend () -> Either<TransportError, T>): Either<TransportError, T> =
        exchange(noAnswer = TransportError.Unreachable.left(), request)

    private suspend fun <T> exchange(noAnswer: T, request: suspend () -> T): T {
        val fault = if (isOffline) Fault.OFFLINE else faultOfThisRequest()
        fault?.let { effects += it }
        if (fault == Fault.OFFLINE || fault == Fault.DROPPED_REQUEST) return noAnswer
        if (fault == Fault.KILL_BEFORE_REQUEST) throw AppStopped()
        val answer = request()
        if (fault == Fault.KILL_AFTER_ANSWER) throw AppStopped()
        return if (fault == Fault.LOST_ANSWER) noAnswer else answer
    }

    private fun faultOfThisRequest(): Fault? = when {
        requestsBeforeFault > 0 -> null.also { requestsBeforeFault-- }
        else -> armed.also { armed = null }
    }
}
