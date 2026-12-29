package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.failures
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.ACCOUNT
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.CONFIG
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.SyncRound
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.syncRound
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One round: in which order it asks the server, what stops it, and what it says then (#115). */
class SyncRoundTest {
    private var batchCount = 0

    /** Of one process, so the entry of each device goes out with its first round only. */
    private val ownEntry = ownDeviceEntry()
    private val requests = mutableListOf<String>()

    /** Never one twice: a new database under a known id is an old copy. */
    private var otherDevices = 0

    /** A new one stands for a restarted app. [beforeRequest] gets the place of the request in the round and its name. */
    private fun SyncWorld.round(beforeRequest: suspend (index: Int, name: String) -> Unit = { _, _ -> }): SyncRound {
        requests.clear()
        val transport = StoppableTransport(
            delegate = transport,
            before = { name ->
                requests += name
                beforeRequest(requests.lastIndex, name)
            },
        )
        return syncRound(
            uid = uid,
            deviceId = deviceId,
            store = store,
            transport = transport,
            accounts = accounts,
            appVersion = "7",
            onParked = { _, _ -> },
            rubricArrivals = {},
            ownEntry = ownEntry,
            installationId = marker,
            newDeviceId = ::nextDeviceId,
        ) { "$deviceId-${++batchCount}" }
    }

    private suspend fun SyncWorld.assertDone() {
        assertEquals(RoundResult.Done, round().run())
        assertInSync()
    }

    private suspend fun SyncWorld.names(): List<String?> = driver.rows("SELECT name FROM student ORDER BY name").map { it["name"] }

    /** Ana is on the server and here; another device has added Ben. */
    private fun withNewsTest(block: suspend SyncWorld.() -> Unit) = syncTest {
        saveStudent("ana", "Ana")
        assertDone()
        onOtherDevice { saveStudent("ben", "Ben") }
        block()
    }

    private suspend fun SyncWorld.onOtherDevice(edit: suspend SyncWorld.() -> Unit) =
        SyncWorld.open(server, uid, deviceId = "other-${++otherDevices}").use { other ->
            other.assertDone()
            other.edit()
            other.assertDone()
        }

    /** The push reads `meta` and the gates for itself: time has passed since the pull. */
    @Test
    fun a_round_checks_then_fetches_then_sends() = withNewsTest {
        saveStudent("cem", "Cem")

        assertEquals(RoundResult.Done, round().run())

        assertEquals(listOf(META, CONFIG, META, PULL, META, CONFIG, PUSH, META), requests)
        assertInSync()
        assertEquals(listOf<String?>("Ana", "Ben", "Cem"), names())
        assertEquals(mapOf("students~ana" to 1L, "students~ben" to 1L, "students~cem" to 1L), serverRevs())
    }

    @Test
    fun an_idle_round_is_four_small_requests() = syncTest {
        saveStudent("ana", "Ana")
        assertDone()

        repeat(2) {
            assertDone()
            assertEquals(listOf(META, CONFIG, META, PULL), requests)
        }
    }

    @Test
    fun a_batch_that_arrived_is_settled_before_anything_else() = withNewsTest {
        saveStudent("ana", "Anna")
        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PUSH) network.loseNextAnswer() }.run())

        assertDone()

        assertEquals(listOf(META, META, CONFIG, META, PULL), requests)
        assertEquals(2L, serverRevs()["students~ana"])
        assertEquals(listOf<String?>("Anna", "Ben"), names())
    }

    @Test
    fun a_batch_that_was_lost_is_sent_again_before_the_pull() = withNewsTest {
        saveStudent("ana", "Anna")
        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PUSH) network.dropNextRequest() }.run())

        assertDone()

        assertEquals(listOf(META, CONFIG, PUSH, META, META, CONFIG, META, PULL), requests)
        assertEquals(2L, serverRevs()["students~ana"])
    }

    @Test
    fun while_a_batch_is_open_nothing_is_pulled() = withNewsTest {
        assertEquals(RoundResult.Done, round().run())
        onOtherDevice { saveStudent("cem", "Cem") }
        saveStudent("ana", "Anna")
        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PUSH) network.dropNextRequest() }.sendOnly())

        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PUSH) network.dropNextRequest() }.run())

        assertEquals(listOf(META, CONFIG, PUSH, CONFIG), requests, "the last one only asks whether the server is there")
        assertEquals(listOf<String?>("Anna", "Ben"), names())
        assertDone()
    }

    @Test
    fun a_pause_asks_for_no_row_and_sends_none() = mapOf(
        ("pushEnabled" to JsonPrimitive(false)) to SyncPause.WRITING_PAUSED,
        ("minWriteSchema" to JsonPrimitive(2)) to SyncPause.APP_TOO_OLD,
        ("minReadSchema" to JsonPrimitive(2)) to SyncPause.APP_TOO_OLD,
    ).forEach { (setting, reason) ->
        withNewsTest {
            saveStudent("ana", "Anna")
            server.write("config/sync/${setting.first}", setting.second)

            assertEquals(RoundResult.Paused(reason), round().run(), setting.first)

            assertEquals(listOf(META, CONFIG), requests, setting.first)
            assertEquals(listOf<String?>("Anna"), names(), setting.first)
            assertEquals(listOf("ana: PENDING"), entries(), setting.first)

            server.write("config/sync/${setting.first}", JsonNull)
            assertDone()
        }
    }

    @Test
    fun a_pull_that_stops_sends_nothing() = withNewsTest {
        saveStudent("ana", "Anna")

        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PULL) network.dropNextRequest() }.run())

        assertEquals(listOf(META, CONFIG, META, PULL, CONFIG), requests)
        assertEquals(listOf("ana: PENDING"), entries())
        assertDone()
    }

    /** Wherever the line breaks, the result says so and the next round finishes the work. */
    @Test
    fun a_line_that_breaks_at_any_request_is_unreachable_and_loses_nothing() = (0..7).forEach { stop ->
        withNewsTest {
            saveStudent("cem", "Cem")

            assertEquals(RoundResult.Unreachable, round { index, _ -> if (index == stop) network.setOnline(false) }.run(), "at $stop")

            network.setOnline(true)
            assertDone()
            assertEquals(listOf<String?>("Ana", "Ben", "Cem"), names(), "at $stop")
            assertEquals(1L, serverRevs()["students~cem"], "at $stop")
        }
    }

    /** "Offline" would be untrue: the server is there and refuses. */
    @Test
    fun rows_that_the_server_refuses_are_not_offline() = syncTest {
        saveStudents(listOf("ana", "ben", "cem"))
        refuseStudents(listOf("ana", "ben", "cem"))

        assertEquals(RoundResult.TryLater, round().run())
        assertEquals(CONFIG, requests.last())
    }

    @Test
    fun an_answer_that_makes_no_sense_is_not_offline() = syncTest {
        server.write("config/sync", JsonPrimitive("maintenance"))
        assertEquals(RoundResult.TryLater, round().run())
    }

    @Test
    fun a_database_that_refuses_a_write_is_not_offline() = syncTest {
        saveStudent("ana", "Ana")
        driver.failOn = "INSERT INTO sync_batch"
        assertEquals(RoundResult.TryLater, round().run())
        driver.failOn = null
        assertDone()
    }

    @Test
    fun rows_that_wait_for_a_bad_one_do_not_keep_the_round_from_being_done() = syncTest {
        storeTeacherData()
        driver.sql("UPDATE grade_scale SET total_points = 0.0")

        assertEquals(RoundResult.Done, round().run())

        assertEquals(listOf("scale-a: INVALID_VALUE"), failures())
        assertEquals(setOf("a1: PENDING", "a2: PENDING", "a3: PENDING", "scale-a: FAILED"), entries().toSet())
    }

    @Test
    fun an_expired_token_is_renewed_once() = withNewsTest {
        server.expire(assertNotNull(accounts.token.getOrNull()).value)
        accounts.refreshedToken = FakeAccountService.signedIn(uid, provider = "google.com", emailVerified = null).token
        saveStudent("cem", "Cem")

        assertDone()

        assertEquals(1, accounts.forcedRefreshes)
        assertEquals(listOf<String?>("Ana", "Ben", "Cem"), names())
    }

    @Test
    fun an_unconfirmed_address_pauses_before_the_pull() = withNewsTest {
        accounts.token = FakeAccountService.signedIn(uid, emailVerified = false).token

        assertEquals(RoundResult.Paused(SyncPause.EMAIL_NOT_CONFIRMED), round().run())
        assertEquals(0, requests.count { it == PULL })
    }

    /** The rows can still be read then, so the first change that is refused finds it out. */
    @Test
    fun an_account_that_is_being_deleted_pauses() = withNewsTest {
        server.write("accountState/$uid/deleting", JsonPrimitive(1))
        saveStudent("ana", "Anna")

        assertEquals(RoundResult.Paused(SyncPause.ACCOUNT_DELETED), round().run())
        assertEquals(emptyList(), failures())
    }

    @Test
    fun the_data_of_another_account_or_device_is_left_alone() =
        listOf("uid = 'uid-2'", "device_id = 'device-9'", "uid = NULL").forEach { owner ->
            withNewsTest {
                saveStudent("ana", "Anna")
                driver.sql("UPDATE sync_state SET $owner")
                val before = driver.dump()

                assertEquals(RoundResult.Paused(SyncPause.OTHER_ACCOUNT), round().run(), owner)
                assertEquals(RoundResult.Paused(SyncPause.OTHER_ACCOUNT), round().sendOnly(), owner)

                assertEquals(emptyList(), requests, owner)
                assertEquals(before, driver.dump(), owner)
            }
        }

    @Test
    fun data_that_changes_hands_during_the_pull_is_left_alone() = withNewsTest {
        val round = round { _, name -> if (name == PULL) driver.sql("UPDATE sync_state SET uid = 'uid-2'") }

        assertEquals(RoundResult.Paused(SyncPause.OTHER_ACCOUNT), round.run())
        assertEquals(listOf<String?>("Ana"), names())
    }

    @Test
    fun another_sign_in_pauses() = withNewsTest {
        accounts.token = FakeAccountService.signedIn("uid-2").token
        assertEquals(RoundResult.Paused(SyncPause.OTHER_ACCOUNT), round().run())
    }

    /** Looks twice, because the epoch could have changed in the middle of the first look. */
    @Test
    fun a_lower_epoch_takes_over_nothing_and_sends_nothing() = listOf(JsonPrimitive(0), JsonNull).forEach { epoch ->
        withNewsTest {
            saveStudent("ana", "Anna")
            server.write("users/$uid/meta/epoch", epoch)

            assertEquals(RoundResult.FullResyncNeeded, round().run())

            assertEquals(listOf(META, CONFIG, ACCOUNT, META, CONFIG, ACCOUNT), requests)
            assertEquals(listOf<String?>("Anna"), names())
            assertEquals(listOf("ana: PENDING"), entries())
        }
    }

    /** The marker is asked before anything is forgotten here, and once more before the last page decides what is missing. */
    @Test
    fun a_higher_epoch_downloads_everything_and_then_sends() = withNewsTest {
        saveStudent("ana", "Anna")
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))

        assertEquals(RoundResult.Done, round().run())

        assertEquals(listOf(META, CONFIG, ACCOUNT, META, PULL, META, ACCOUNT, META, CONFIG, PUSH, META), requests)
        assertEquals(listOf<String?>("Anna", "Ben"), names())
        assertInSync()
        assertDone()
        assertEquals(listOf(META, CONFIG, META, PULL), requests, "over with the last page")
    }

    /** The pull finds the higher epoch, and the same round goes on with it. */
    @Test
    fun an_epoch_that_rises_in_the_middle_of_a_round_is_no_reason_to_wait() = withNewsTest {
        saveStudent("ana", "Anna")

        val end = round { index, _ -> if (index == 2) server.write("users/$uid/meta/epoch", JsonPrimitive(2)) }.run()

        assertEquals(RoundResult.Done, end)
        assertEquals(listOf(META, CONFIG, META, ACCOUNT), requests.take(4))
        assertEquals(listOf<String?>("Anna", "Ben"), names())
        assertInSync()
    }

    /** With a batch in flight nothing is forgotten: what the batch meant for its rows is decided first. */
    @Test
    fun a_batch_in_flight_is_settled_before_a_restored_account_is_downloaded() = listOf(true, false).forEach { isArrived ->
        withNewsTest {
            saveStudent("ana", "Anna")
            val first = round { _, name ->
                if (name == PUSH) if (isArrived) network.loseNextAnswer() else network.dropNextRequest()
            }.run()
            assertEquals(RoundResult.TryLater, first, "$isArrived")
            server.write("users/$uid/meta/epoch", JsonPrimitive(2))

            assertEquals(RoundResult.Done, round().run(), "$isArrived")

            assertEquals(listOf<String?>("Anna", "Ben"), names(), "$isArrived")
            assertInSync("$isArrived")
        }
    }

    /** Two rounds of one app never overlap, but the setup and an app that was opened twice can. */
    @Test
    fun a_download_that_another_worker_has_finished_is_not_begun_again() = withNewsTest {
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))

        val end = round { index, _ -> if (index == 2) assertEquals(RoundResult.Done, otherRound().run()) }.run()

        assertEquals(RoundResult.Done, end)
        assertEquals(listOf(META, CONFIG, ACCOUNT, META, PULL), requests, "an ordinary pull")
        assertInSync()
    }

    @Test
    fun nothing_is_forgotten_while_another_worker_has_a_batch_in_flight() = withNewsTest {
        saveStudent("ana", "Anna")
        server.write("users/$uid/meta/epoch", JsonPrimitive(2))
        var before = emptyMap<String, List<Map<String, String?>>>()

        val end = round { index, _ ->
            if (index == 2) {
                driver.sql("INSERT INTO sync_batch (id, seq, body) VALUES ('b9', 9, '{}')")
                before = driver.dump()
            }
        }.run()

        assertEquals(RoundResult.TryLater, end)
        assertEquals(before, driver.dump())
    }

    private fun SyncWorld.otherRound(): SyncRound =
        syncRound(
            uid = uid,
            deviceId = deviceId,
            store = store,
            transport = transport,
            accounts = accounts,
            appVersion = "7",
            onParked = { _, _ -> },
            rubricArrivals = {},
            ownEntry = ownDeviceEntry(),
            installationId = marker,
            newDeviceId = ::nextDeviceId,
        ) { "other-${++batchCount}" }

    @Test
    fun a_rubric_saved_unchanged_is_not_counted_while_offline() = syncTest {
        storeTeacherData()
        assertDone()
        network.setOnline(false)
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        saveStudent("ben", "Benno")
        assertEquals(listOf("r1: PENDING", "ben: PENDING"), entries())

        assertEquals(RoundResult.Unreachable, round().run())

        assertEquals(listOf("ben: PENDING"), entries())
    }

    @Test
    fun the_last_send_does_not_pull() = withNewsTest {
        saveStudent("ana", "Anna")

        assertEquals(RoundResult.Done, round().sendOnly())

        assertEquals(listOf(META, CONFIG, PUSH, META), requests)
        assertEquals(listOf<String?>("Anna"), names())
        assertEquals(2L, serverRevs()["students~ana"])
        assertDone()
    }

    @Test
    fun the_last_send_without_changes_asks_nothing() = syncTest {
        storeTeacherData()
        assertDone()
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()

        assertEquals(RoundResult.Done, round().sendOnly())

        assertEquals(emptyList(), requests)
        assertEquals(emptyList(), entries(), "the rubric was saved as it was")
    }

    @Test
    fun the_last_send_settles_an_open_batch() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(RoundResult.TryLater, round { _, name -> if (name == PUSH) network.loseNextAnswer() }.sendOnly())
        saveStudent("ben", "Ben")

        assertEquals(RoundResult.Done, round().sendOnly())

        assertInSync()
        assertEquals(mapOf("students~ana" to 1L, "students~ben" to 1L), serverRevs())
    }

    @Test
    fun the_last_send_ends_like_a_round() = withNewsTest {
        saveStudent("ana", "Anna")
        server.write("config/sync/pushEnabled", JsonPrimitive(false))
        assertEquals(RoundResult.Paused(SyncPause.WRITING_PAUSED), round().sendOnly())
        server.write("config/sync/pushEnabled", JsonNull)

        network.setOnline(false)
        assertEquals(RoundResult.Unreachable, round().sendOnly())
        network.setOnline(true)

        driver.sql("UPDATE sync_state SET epoch = NULL")
        assertEquals(RoundResult.FullResyncNeeded, round().sendOnly(), "this device has never downloaded the account")
        assertEquals(listOf("ana: PENDING"), entries())
    }
}
