package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlin.test.Test
import kotlin.test.assertEquals

class PushProblemsTest {

    private fun pauseOf(pushEnabled: Boolean = true, minWriteSchema: Int? = null, minReadSchema: Int? = null) =
        ServerSyncConfig(pushEnabled, minWriteSchema, minReadSchema).pauseOfWriting()

    @Test
    fun only_a_problem_of_the_account_pauses() {
        val results = listOf(
            TransportError.SignInNeeded,
            TransportError.OtherAccount,
            TransportError.Unreachable,
            TransportError.Refused,
            TransportError.BadAnswer,
        ).map { it.toPushResult() }

        assertEquals(
            listOf(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), PushResult.Paused(SyncPause.OTHER_ACCOUNT)) +
                List(3) { PushResult.TryLater },
            results,
        )
    }

    @Test
    fun writing_stops_when_switched_off_or_when_the_server_wants_a_newer_format() {
        assertEquals(null, pauseOf())
        assertEquals(null, pauseOf(minWriteSchema = 1))
        assertEquals(SyncPause.APP_TOO_OLD, pauseOf(minWriteSchema = 2))
        assertEquals(SyncPause.WRITING_PAUSED, pauseOf(pushEnabled = false))
        assertEquals(SyncPause.WRITING_PAUSED, pauseOf(pushEnabled = false, minWriteSchema = 2))
        assertEquals(null, pauseOf(minReadSchema = 2), "concerns reading only")
    }

    @Test
    fun a_server_with_newer_rows_than_this_app_can_read_stops_the_pull_too() {
        fun pauseOfSync(pushEnabled: Boolean = true, minWriteSchema: Int? = null, minReadSchema: Int? = null) =
            ServerSyncConfig(pushEnabled, minWriteSchema, minReadSchema).pauseOfSync()

        assertEquals(null, pauseOfSync())
        assertEquals(null, pauseOfSync(minReadSchema = 1))
        assertEquals(SyncPause.APP_TOO_OLD, pauseOfSync(minReadSchema = 2))
        assertEquals(SyncPause.APP_TOO_OLD, pauseOfSync(minWriteSchema = 2))
        assertEquals(SyncPause.WRITING_PAUSED, pauseOfSync(pushEnabled = false, minReadSchema = 2))
    }

    @Test
    fun a_pull_that_stops_ends_the_push_for_the_same_reason() {
        val results = listOf(
            PullProblem.Server(TransportError.SignInNeeded),
            PullProblem.Server(TransportError.Unreachable),
            PullProblem.EpochChanged,
            PullProblem.BatchInFlight,
            PullProblem.StateChanged,
            PullProblem.NotStored,
        ).map { it.toPushResult() }

        assertEquals(
            listOf(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), PushResult.TryLater, PushResult.FullResyncNeeded) +
                List(3) { PushResult.TryLater },
            results,
        )
    }
}
