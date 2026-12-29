package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.StreamHealth
import de.felixlf.gradingscale2.sync.waitAfter
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withTimeoutOrNull

/** When the first sign-in looks again after it could not go on: the waits and wake-ups of a sync round. */
internal class SetupWaits(
    private val visibility: AppVisibility,
    private val connection: ConnectionReturns,
) {
    private val retries = Channel<Unit>(Channel.CONFLATED)

    fun retry() {
        retries.trySend(Unit)
    }

    fun retryRequests(): Flow<Unit> = retries.receiveAsFlow()

    /**
     * Returns what an answer in the meantime has left behind, or null when it is time to look again: after [obstacle]'s wait,
     * on "retry", when the app is visible again, and when the network is back.
     */
    suspend fun await(episode: SetupEpisode, obstacle: SetupObstacle, failuresInARow: Int): SyncSetupState? {
        val wait = waitAfter(resultOf(obstacle), failuresInARow, StreamHealth.Down, isVisible = true)
        val wakeUps = merge(
            retryRequests(),
            visibility.isVisible.drop(1).filter { it }.map { },
            connection.signals().withoutStrayCancellation(),
        ).map { null as SyncSetupState? }
        return withTimeoutOrNull(wait) { merge(episode.answered.receiveAsFlow(), wakeUps).first() }
    }

    private fun resultOf(obstacle: SetupObstacle): RoundResult = when (obstacle) {
        SetupObstacle.Offline -> RoundResult.Unreachable
        SetupObstacle.TryLater -> RoundResult.TryLater
        is SetupObstacle.Paused -> RoundResult.Paused(obstacle.reason)
    }
}
