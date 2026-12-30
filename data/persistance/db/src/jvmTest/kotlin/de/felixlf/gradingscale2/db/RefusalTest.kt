package de.felixlf.gradingscale2.db

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.puller
import de.felixlf.gradingscale2.db.PushSupport.refuseNothing
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.ACCOUNT
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.CONFIG
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.PullChanges
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The server refuses a batch without a reason. The reason is found, and the batch taken back only when it can never land. */
class RefusalTest {
    /** A stand-in that fails the test if the push pulls where it must not. */
    private val pullFails = PullChanges { error("no pull expected") }

    private suspend fun SyncWorld.syncAna() {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.Done, worker().push())
    }

    private fun SyncWorld.expireToken() = server.expire(assertNotNull(accounts.token.getOrNull()).value)

    /** Of another provider, only so that its text differs from the expired one. */
    private fun SyncWorld.freshToken() = AccountIdToken(uid, unsignedIdToken(uid, "google.com", emailVerified = null)).right()

    /** Another device wrote the row in between. */
    private fun SyncWorld.raiseRev(rowKey: String, rev: Long) = server.write("users/$uid/rows/$rowKey/rev", JsonPrimitive(rev))

    /** Does [action] before the request [name] is made for the [count]th time. */
    private fun StoppableTransport.beforeNumber(count: Int, name: String, action: suspend () -> Unit) {
        var seen = 0
        before = { if (it == name && ++seen == count) action() }
    }

    @Test
    fun a_row_that_was_behind_is_sent_again_after_a_pull() = syncTest {
        syncAna()
        raiseRev("students~ana", 7)
        saveStudent("ana", "Anna")
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(listOf(PushOutcome.Refused, PushOutcome.Committed), transport.outcomes)
        assertEquals(listOf(2L), transport.burns.map { it.seq }, "the number of the refused batch")
        assertEquals(listOf(2L, 3L), transport.sent.map { it.seq })
        assertInSync()
        assertEquals(mapOf("students~ana" to 8L), serverRevs())
    }

    @Test
    fun an_expired_token_is_replaced_once_and_the_same_batch_goes_again() = syncTest {
        saveStudent("ana", "Ana")
        accounts.refreshedToken = freshToken()
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { expireToken() }

        assertEquals(PushResult.Done, worker(transport, pull = pullFails).push())

        assertEquals(1, accounts.forcedRefreshes)
        assertEquals(1, transport.sent.map { it.body }.distinct().size)
        assertEquals(listOf(PushOutcome.Refused, PushOutcome.Committed), transport.outcomes)
        assertEquals(emptyList(), transport.burns)
        assertInSync()
    }

    /** The resend after the new token is the first refusal that says something. */
    @Test
    fun a_refusal_for_the_token_blames_no_row() = syncTest {
        syncAna()
        raiseRev("students~ana", 7)
        saveStudent("ana", "Anna")
        accounts.refreshedToken = freshToken()
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { expireToken() }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(1, accounts.forcedRefreshes)
        assertEquals(3, transport.sent.size)
        assertInSync()
    }

    @Test
    fun a_token_that_expired_before_the_first_answer_is_replaced_too() = syncTest {
        saveStudent("ana", "Ana")
        accounts.refreshedToken = freshToken()
        expireToken()

        assertEquals(PushResult.Done, worker().push())
        assertEquals(1, accounts.forcedRefreshes)
        assertInSync()
    }

    @Test
    fun a_second_new_token_is_left_to_the_next_call() = syncTest {
        saveStudent("ana", "Ana")
        accounts.refreshedToken = freshToken()
        expireToken()
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) {
            expireToken()
            accounts.refreshedToken = FakeAccountService.signedIn(uid, provider = "apple.com").token
        }

        assertEquals(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), worker(transport).push())
        assertEquals(1, accounts.forcedRefreshes)
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    @Test
    fun without_a_new_token_the_batch_stays() = mapOf(
        AccountError.SessionExpired.left() to PushResult.Paused(SyncPause.SIGN_IN_EXPIRED),
        AccountError.Offline.left() to PushResult.TryLater,
        FakeAccountService.signedIn("uid-2").token to PushResult.Paused(SyncPause.OTHER_ACCOUNT),
        null to PushResult.Paused(SyncPause.SIGN_IN_EXPIRED),
    ).forEach { (refreshed, expected) ->
        syncTest {
            saveStudent("ana", "Ana")
            val transport = StoppableTransport(transport)
            transport.beforeNext(PUSH) {
                expireToken()
                accounts.refreshedToken = refreshed
            }

            assertEquals(expected, worker(transport, pull = pullFails).push())

            assertEquals(1, accounts.forcedRefreshes)
            assertEquals(listOf("ana: SENDING"), entries())
            assertEquals(emptyList(), transport.burns)

            accounts.token = freshToken()
            assertEquals(PushResult.Done, worker().push())
            assertInSync()
            assertEquals(mapOf("students~ana" to 1L), serverRevs())
        }
    }

    @Test
    fun an_unconfirmed_address_pauses_with_and_without_a_batch() = syncTest {
        saveStudent("ana", "Ana")
        val confirmed = accounts.token
        val unconfirmed = FakeAccountService.signedIn(uid, emailVerified = false).token
        accounts.token = unconfirmed
        assertEquals(PushResult.Paused(SyncPause.EMAIL_NOT_CONFIRMED), worker().push())
        assertEquals(listOf("ana: PENDING"), entries())

        accounts.token = confirmed
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { accounts.token = unconfirmed }
        assertEquals(PushResult.Paused(SyncPause.EMAIL_NOT_CONFIRMED), worker(transport).push())
        assertEquals(PushResult.Paused(SyncPause.EMAIL_NOT_CONFIRMED), worker(transport).resolve())
        assertEquals(1, entries().size)
        assertEquals(emptyList(), transport.burns)

        accounts.token = confirmed
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    /** Reading still works then, so without this check every row would be blamed. */
    @Test
    fun an_account_that_is_being_deleted_fails_no_row() = syncTest {
        saveStudent("ana", "Ana")
        saveStudent("ben", "Ben")
        server.write("accountState/$uid/deleting", JsonPrimitive(1))
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Paused(SyncPause.ACCOUNT_DELETED), worker(transport, pull = pullFails).push())
        assertEquals(PushResult.Paused(SyncPause.ACCOUNT_DELETED), worker(transport).resolve())

        assertEquals(emptyList(), transport.burns, "it would be refused as well")
        assertEquals(listOf("ana: UNKNOWN", "ben: UNKNOWN"), entries())
    }

    @Test
    fun an_account_state_that_cannot_be_read_decides_nothing() = syncTest {
        saveStudent("ana", "Ana")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        transport.beforeNext(ACCOUNT) { network.dropNextRequest() }

        assertEquals(PushResult.TryLater, worker(transport, pull = pullFails).push())

        assertEquals(listOf("ana: SENDING"), entries())
        assertEquals(emptyList(), transport.burns)
    }

    /** The gate closes between the check before the batch and the batch itself. */
    @Test
    fun a_gate_that_closes_meanwhile_gives_the_batch_up() = mapOf(
        SyncPause.WRITING_PAUSED to listOf("pushEnabled" to JsonPrimitive(false)),
        SyncPause.APP_TOO_OLD to listOf("minWriteSchema" to JsonPrimitive(2)),
    ).forEach { (reason, settings) ->
        syncTest {
            saveStudent("ana", "Ana")
            val transport = StoppableTransport(transport)
            transport.beforeNext(PUSH) { settings.forEach { (name, value) -> server.write("config/sync/$name", value) } }

            assertEquals(PushResult.Paused(reason), worker(transport, pull = pullFails).push())

            assertEquals(listOf("ana: PENDING"), entries())
            assertEquals(1, transport.burns.size)
            settings.forEach { (name, _) -> server.write("config/sync/$name", JsonNull) }
            assertEquals(PushResult.Done, worker().push())
            assertInSync()
            assertEquals(mapOf("students~ana" to 1L), serverRevs())
        }
    }

    @Test
    fun an_app_that_cannot_read_the_newer_rows_does_not_pull() = syncTest {
        saveStudent("ana", "Ana")
        refuseStudents(listOf("ana"))
        server.write("config/sync/minReadSchema", JsonPrimitive(2))

        assertEquals(PushResult.Paused(SyncPause.APP_TOO_OLD), worker(pull = pullFails).push())
        assertEquals(listOf("ana: PENDING"), entries())
    }

    @Test
    fun of_two_devices_on_a_new_account_the_second_downloads_first() = syncTest {
        SyncWorld.open(server, uid, deviceId = "device-2").use { second ->
            second.saveStudent("ben", "Ben")
            saveStudent("ana", "Ana")
            val transport = StoppableTransport(second.transport)
            transport.beforeNext(PUSH) { assertEquals(PushResult.Done, worker().push()) }

            assertEquals(PushResult.FullResyncNeeded, second.worker(transport, pull = pullFails).push())

            assertEquals(listOf("ben: PENDING"), second.entries(), "no batch is left, so the download can run")
            assertEquals(null, second.inStore { state.read() }.epoch)
            assertEquals(mapOf("students~ana" to 1L), serverRevs())
        }
    }

    @Test
    fun an_open_batch_of_an_old_epoch_is_given_up_without_a_resend() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.dropNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))

        assertEquals(PushResult.FullResyncNeeded, worker(transport, pull = pullFails).push())
        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(1, transport.sent.size)
        assertEquals(PushResult.Done, worker(transport).resolve())
        assertEquals(PushResult.FullResyncNeeded, worker(transport).push())
    }

    @Test
    fun resolve_gives_a_refused_batch_up_and_does_no_more() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.dropNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        raiseRev("students~ana", 5)

        assertEquals(PushResult.Done, worker(transport, pull = pullFails).resolve())

        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(2, transport.sent.size)
        assertEquals(1, transport.burns.size)
    }

    /** So the row, refused twice, is not blamed for being behind. */
    @Test
    fun a_refused_resend_is_the_first_refusal_of_the_push() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.dropNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        var pulls = 0

        assertEquals(
            PushResult.Done,
            worker(transport, pull = { puller().invoke().also { pulls++ } }).push(),
        )

        assertEquals(3, transport.sent.size, "lost, refused, and refused alone")
        assertEquals(2, pulls)
        assertEquals(listOf("ana: FAILED"), entries())
    }

    @Test
    fun a_late_copy_that_lands_before_the_burn_is_confirmed() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.holdNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        refuseStudents(listOf("ana"))
        transport.beforeNumber(2, PUSH) {
            refuseNothing()
            network.deliverHeld()
        }

        assertEquals(PushResult.Done, worker(transport, pull = pullFails).push())

        assertEquals(1, transport.burns.size)
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun a_late_copy_after_the_burn_is_refused() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.holdNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        refuseStudents(listOf("ana"))
        assertEquals(PushResult.Done, worker(transport).resolve())
        assertEquals(1, transport.burns.size)

        refuseNothing()
        network.deliverHeld()

        assertEquals(mapOf("students~ana" to 1L), serverRevs())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun a_lost_burn_keeps_the_batch_and_a_burn_without_an_answer_does_not() = listOf(false, true).forEach { landed ->
        syncTest {
            syncAna()
            saveStudent("ana", "Anna")
            refuseStudents(listOf("ana"))
            val transport = StoppableTransport(transport)
            transport.beforeNext(PUSH) { network.dropNextRequest() }
            assertEquals(PushResult.TryLater, worker(transport).push())
            transport.beforeNumber(2, PUSH) { if (landed) network.loseNextAnswer() else network.dropNextRequest() }

            assertEquals(if (landed) PushResult.Done else PushResult.TryLater, worker(transport).resolve())
            assertEquals(listOf(if (landed) "ana: PENDING" else "ana: UNKNOWN"), entries())

            refuseNothing()
            assertEquals(PushResult.Done, worker().push())
            assertInSync()
            assertEquals(mapOf("students~ana" to 2L), serverRevs())
        }
    }

    /** A late copy could still land, so its rows must not go into another batch. */
    @Test
    fun a_refused_burn_keeps_the_batch() = syncTest {
        syncAna()
        saveStudent("ana", "Anna")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        transport.beforeNumber(2, PUSH) { server.write("users/$uid/meta/epoch", JsonPrimitive(2)) }

        assertEquals(PushResult.FullResyncNeeded, worker(transport, pull = pullFails).push(), "the reason found after the burn")

        assertEquals(listOf("ana: SENDING"), entries())
        assertEquals(1, transport.burns.size)
        assertEquals(PushResult.Done, worker(transport).resolve(), "with the new epoch the number can be spent")
        assertEquals(listOf("ana: PENDING"), entries())
    }

    @Test
    fun an_account_deleted_before_the_burn_keeps_the_batch() = syncTest {
        saveStudent("ana", "Ana")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        transport.beforeNumber(2, PUSH) { server.write("accountState/$uid/deleting", JsonPrimitive(1)) }

        assertEquals(PushResult.Paused(SyncPause.ACCOUNT_DELETED), worker(transport, pull = pullFails).push())
        assertEquals(listOf("ana: SENDING"), entries())
    }

    /** Another worker of this device spent exactly this number. */
    @Test
    fun a_number_that_is_already_spent_needs_no_accepted_burn() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) {
            val spent = buildJsonObject {
                put("seq", 1)
                put("batch", "burn-${driver.value("SELECT id FROM sync_batch")}")
                put("at", 1)
            }
            server.write("users/$uid/meta/acks/$deviceId", spent)
        }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(listOf(1L, 2L), transport.sent.map { it.seq })
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    /** A stand-in for the pull: every problem it can have, some of which need a race. */
    @Test
    fun a_pull_that_stops_leaves_the_rows_pending() = mapOf(
        PullProblem.Server(TransportError.Unreachable) to PushResult.TryLater,
        PullProblem.Server(TransportError.OtherAccount) to PushResult.Paused(SyncPause.OTHER_ACCOUNT),
        PullProblem.EpochChanged to PushResult.FullResyncNeeded,
        PullProblem.StateChanged to PushResult.TryLater,
        PullProblem.NotStored to PushResult.TryLater,
        PullProblem.BatchInFlight to PushResult.TryLater,
    ).forEach { (problem, expected) ->
        syncTest {
            saveStudent("ana", "Ana")
            refuseStudents(listOf("ana"))

            assertEquals(expected, worker(pull = { problem.left() }).push(), "$problem")
            assertEquals(listOf("ana: PENDING"), entries(), "$problem")
        }
    }

    @Test
    fun a_pull_for_another_account_is_a_mismatch_if_the_data_changed_hands_too() = syncTest {
        saveStudent("ana", "Ana")
        refuseStudents(listOf("ana"))
        val pull = PullChanges {
            driver.sql("UPDATE sync_state SET uid = 'uid-2'")
            puller().invoke().also { assertEquals(PullProblem.Server(TransportError.OtherAccount).left(), it) }
        }

        assertEquals(PushResult.StateMismatch, worker(pull = pull).push())
    }

    @Test
    fun an_account_that_changes_while_a_refusal_is_looked_at_stops_every_write() =
        listOf(META to 3, CONFIG to 2, ACCOUNT to 1, PUSH to 2).forEach { (request, count) ->
            syncTest {
                saveStudent("ana", "Ana")
                refuseStudents(listOf("ana"))
                val transport = StoppableTransport(transport)
                var before = emptyMap<String, List<Map<String, String?>>>()
                transport.beforeNumber(count, request) {
                    driver.sql("UPDATE sync_state SET uid = 'uid-2'")
                    before = driver.dump()
                }

                assertEquals(PushResult.StateMismatch, worker(transport).push(), request)
                assertEquals(before, driver.dump(), request)
            }
        }

    @Test
    fun a_deletion_that_was_behind_arrives() = syncTest {
        syncAna()
        raiseRev("students~ana", 4)
        daos.studentDao.deleteStudent("ana").assertWritten()

        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 5L), serverRevs())
    }
}
