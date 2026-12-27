package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The keep-alive comes every 30 s. The web engine ignores socket timeouts, so silence is watched here too. */
private val IDLE_LIMIT = 70.seconds
private val FIRST_BACKOFF = 2.seconds
private val LONGEST_BACKOFF = 5.minutes

/**
 * Keeps a stream open for as long as it is collected. Every end of a connection, whatever its reason, is one
 * [DoorbellSignal.Lost] and a new connection after a growing wait, which starts over once a connection said anything.
 */
internal fun doorbellSignals(stream: DoorbellStream): Flow<DoorbellSignal> = flow {
    var backoff = FIRST_BACKOFF
    var needsFreshToken = false
    while (true) {
        val end = listen(stream.connect(needsFreshToken))
        needsFreshToken = end.lastEvent == StreamEvent.Unauthorized
        if (end.wasAlive) backoff = FIRST_BACKOFF
        emit(DoorbellSignal.Lost)
        delay(backoff)
        backoff = minOf(backoff * 2, LONGEST_BACKOFF)
    }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
private suspend fun FlowCollector<DoorbellSignal>.listen(connection: Flow<StreamEvent>): ConnectionEnd =
    coroutineScope {
        // Failures end the connection like a close does; their texts can quote the URL with the token
        val events = connection.catch { }.produceIn(this)
        var wasAlive = false
        var event: StreamEvent?
        do {
            event = withTimeoutOrNull(IDLE_LIMIT) { events.receiveCatching() }?.getOrNull()
            if (event == StreamEvent.Changed) emit(DoorbellSignal.Rang)
            wasAlive = wasAlive || event == StreamEvent.Changed || event == StreamEvent.KeepAlive
        } while (event == StreamEvent.Changed || event == StreamEvent.KeepAlive)
        events.cancel()
        ConnectionEnd(wasAlive, event)
    }
