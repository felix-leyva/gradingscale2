package de.felixlf.gradingscale2.db

import arrow.core.Some
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.deleteAccount
import de.felixlf.gradingscale2.db.PushSupport.refuseNothing
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.DEVICE
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.DEVICE_REMOVAL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val SYNCED = SyncStatus(SyncPhase.Synced, waitingChanges = 0)
private const val REQUESTS_OF_AN_IDLE_ROUND = 4

/** Of an app that stays open. */
private val BETWEEN_DEVICE_ENTRIES = 1.hours

/**
 * The "Done when" lines of #115: two devices of one teacher whose apps are only open. Nobody calls the engine; the tests edit,
 * let virtual time pass and look. A repair of a pull that marks rows every time would show here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncByItselfTest {
    private class TwoDevices(val phone: SelfSyncingDevice, val laptop: SelfSyncingDevice, private val scope: TestScope) {
        val both = listOf(phone, laptop)
        val server: FakeSyncServer = phone.world.server
        val now: Duration get() = scope.currentTime.milliseconds

        fun pass(duration: Duration) {
            scope.advanceTimeBy(duration)
            scope.runCurrent()
        }

        /** How long it takes, in steps of 100 ms. */
        suspend fun timeUntil(limit: Duration, condition: suspend () -> Boolean): Duration {
            val start = now
            while (!condition()) {
                assertTrue(now - start < limit, "Not within $limit")
                pass(100.milliseconds)
            }
            return now - start
        }

        fun setOnline(isOnline: Boolean) = both.forEach { it.world.network.setOnline(isOnline) }

        /** Both databases are equal to the server, so to each other, and no notice is left. */
        suspend fun assertAllArrived(message: String = "") = both.forEach {
            assertEquals(SYNCED, it.syncStatus, "$message ${it.world.deviceId}")
            it.world.assertInSync("$message ${it.world.deviceId}")
            assertEquals(emptyList(), it.world.driver.rows("SELECT row_key FROM sync_parked"), message)
            assertEquals(0, it.world.daos.foreignKeyViolations(), message)
        }

        /** Nothing but the fallback for [duration] and once an hour the entry of the device: what is left when nobody has anything to do. */
        fun assertRests(duration: Duration = 1.hours) {
            val before = both.map { it.world.network.requestCount }
            both.forEach { it.requests.clear() }
            pass(duration)
            both.forEachIndexed { index, device ->
                val rounds = (duration / 10.minutes).toInt()
                val entries = device.requests.count { it.name == DEVICE }
                val asked = device.world.network.requestCount - before[index]
                val hours = (duration / BETWEEN_DEVICE_ENTRIES).toInt()
                assertTrue(entries in hours - 1..hours, "$entries entries")
                val idleRounds = (rounds - 1) * REQUESTS_OF_AN_IDLE_ROUND..rounds * REQUESTS_OF_AN_IDLE_ROUND
                assertTrue(asked - entries in idleRounds, "$asked requests, $entries of them entries")
                assertEquals(asked, device.requests.size, "The stream stays open")
                assertEquals(0, device.requests.count { it.name == PUSH })
            }
        }
    }

    /** Two databases without rows and an account that nobody has written to. The apps are closed. */
    private fun twoNewDevices(
        noticesConnection: Boolean = true,
        block: suspend TwoDevices.() -> Unit,
    ) = runTest {
        val server = FakeSyncServer()
        val dispatchers = OneDispatcher(StandardTestDispatcher(testScheduler))
        SyncWorld.open(server, deviceId = "phone", dispatcherProvider = dispatchers).use { phone ->
            SyncWorld.open(server, deviceId = "laptop", dispatcherProvider = dispatchers).use { laptop ->
                val devices = TwoDevices(
                    SelfSyncingDevice(phone, dispatchers, this, runsWhileHidden = false, noticesConnection),
                    SelfSyncingDevice(laptop, dispatchers, this, runsWhileHidden = true, noticesConnection),
                    this,
                )
                devices.block()
                devices.both.forEach { it.killApp() }
            }
        }
    }

    /** Both apps are open, have the data of the phone and have come to rest. */
    private fun twoDevices(noticesConnection: Boolean = true, block: suspend TwoDevices.() -> Unit) =
        twoNewDevices(noticesConnection) {
            phone.world.storeTeacherData()
            phone.openApp()
            pass(5.seconds)
            laptop.openApp()
            pass(1.minutes)
            assertAllArrived("before the test")
            both.forEach { it.requests.clear() }
            block()
        }

    private suspend fun SyncWorld.names(): Set<String?> = driver.rows("SELECT name FROM student").map { it["name"] }.toSet()

    private suspend fun SyncWorld.grade(percent: Double) =
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c1a", "l1", percent)).assertWritten()

    private suspend fun SyncWorld.gradedPercents(): List<String?> =
        driver.rows("SELECT exact_percent FROM criterion_grade").map { it["exact_percent"] }

    /** The teacher presses "OK to all". An edit that lost against a deletion on the other device leaves a notice. */
    private suspend fun SyncWorld.dismissNotices() {
        val ids = driver.rows("SELECT id FROM sync_notice").map { it.getValue("id")!!.toLong() }
        notices.markSeen(ids.toSet()).assertWritten()
    }

    /** A sign-out: the device takes itself out of the list, and its worker, which still runs, must not put it back. */
    @Test
    fun a_device_that_is_about_to_sign_out_leaves_the_list_of_devices() = twoDevices {
        val entry = "users/${phone.world.uid}/meta/devices/${phone.world.deviceId}"
        assertTrue(server.read(entry) != JsonNull)

        phone.withoutDeviceEntry {
            phone.world.saveStudent("new", "Gus")
            pass(2.hours)
            assertEquals(JsonNull, server.read(entry))
        }

        assertEquals(listOf(DEVICE_REMOVAL), phone.requests.map { it.name }.filter { it == DEVICE || it == DEVICE_REMOVAL })
        assertTrue("Gus" in laptop.world.names(), "the rows go on")
    }

    @Test
    fun a_change_appears_on_the_other_device_within_seconds() = twoDevices {
        both.zip(both.reversed()).forEach { (editor, reader) ->
            val name = "Edited on ${editor.world.deviceId}"
            editor.world.saveStudent("new", name)
            val time = timeUntil(5.seconds) { name in reader.world.names() }
            assertTrue(time > 1.5.seconds, "$time: it waits for more changes first")
            pass(5.seconds)
            assertAllArrived()
        }
        assertRests()
    }

    /** Neither the first copy of a rubric nor the own echo of a change is news for a screen. */
    @Test
    fun a_rubric_changed_on_one_device_is_reported_on_the_other() = twoDevices {
        assertEquals(emptyList(), laptop.arrivals, "the first copy")
        phone.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Renamed")).assertWritten()
        pass(1.minutes)

        assertEquals(listOf(RubricArrival(CaptureWorld.rubric1.id, phone.world.deviceId)), laptop.arrivals)
        assertEquals(emptyList(), phone.arrivals)
        assertAllArrived()
    }

    /**
     * What the open editor builds on (#372): seconds after a save its name has been sent and is no unsent change any more, so the
     * next name from the other device replaces it in storage, with a report and without a notice here. A name typed on top of that
     * is a new change and wins on both.
     */
    @Test
    fun a_name_that_was_sent_during_the_typing_gives_way_and_wins_again_when_it_is_saved_again() = twoDevices {
        suspend fun SelfSyncingDevice.rename(name: String) =
            world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = name)).assertWritten()

        suspend fun SelfSyncingDevice.name() = world.driver.rows("SELECT name FROM rubric WHERE id = 'r1'").single()["name"]

        phone.rename("Typ")
        pass(3.seconds)
        laptop.rename("Theirs")
        timeUntil(4.seconds) { phone.name() == "Theirs" }
        assertEquals(listOf(RubricArrival(CaptureWorld.rubric1.id, laptop.world.deviceId)), phone.arrivals)
        assertEquals(emptyList(), phone.world.driver.rows("SELECT kind FROM sync_notice"))

        phone.rename("Typ")
        pass(1.minutes)

        assertEquals(listOf<String?>("Typ", "Typ"), both.map { it.name() })
        assertAllArrived()
        assertRests()
    }

    /** The own write rings the own doorbell too: one round more, which finds nothing. */
    @Test
    fun one_edit_costs_two_rounds_on_the_device_and_one_on_the_other() = twoDevices {
        phone.world.grade(0.5)
        pass(1.minutes)
        assertEquals(2, phone.pulls.size)
        assertEquals(1, phone.requests.count { it.name == PUSH })
        assertEquals(1, laptop.pulls.size)
        assertEquals(REQUESTS_OF_AN_IDLE_ROUND, laptop.requests.size)
        assertAllArrived()
    }

    @Test
    fun steady_grading_arrives_while_it_goes_on() = twoDevices {
        repeat(30) { second ->
            phone.world.grade(second / 100.0)
            pass(1.seconds)
        }
        assertTrue(laptop.world.gradedPercents().single()!!.toDouble() >= 0.1)
        pass(10.seconds)
        assertEquals(listOf<String?>("0.29"), laptop.world.gradedPercents())
        assertAllArrived()
        assertRests()
    }

    /** With and without a platform that says when the network is back. */
    @Test
    fun after_a_day_offline_everything_arrives_and_nothing_is_asked() = listOf(true, false).forEach { noticesConnection ->
        twoDevices(noticesConnection = noticesConnection) {
            setOnline(false)
            repeat(24) { hour ->
                phone.world.saveStudent("phone-$hour", "Phone $hour")
                laptop.world.saveStudent("laptop-$hour", "Laptop $hour")
                phone.world.grade(hour / 100.0)
                laptop.world.grade(1.0 - hour / 100.0)
                pass(1.hours)
            }
            both.forEach {
                assertEquals(SyncStatus(SyncPhase.Offline, waitingChanges = 25), it.syncStatus)
                assertTrue(it.requests.size <= 24 * 12 * 3, "${it.requests.size} attempts in a day")
            }

            setOnline(true)

            val time = timeUntil(if (noticesConnection) 10.seconds else 5.minutes + 10.seconds) {
                both.all { it.world.names().size == 50 && it.syncStatus == SYNCED }
            }
            pass(1.minutes)
            assertAllArrived("after $time")
            assertRests()
        }
    }

    @Test
    fun a_stop_of_all_writes_pauses_both_devices_and_local_work_goes_on() = twoDevices {
        server.write("config/sync/pushEnabled", JsonPrimitive(false))
        val revs = phone.world.serverRevs()
        phone.world.saveStudent("cem", "Cem")
        pass(10.minutes)
        laptop.world.saveStudents(listOf("dana", "eve"))
        pass(1.hours)

        val paused = SyncPhase.Paused(SyncPause.WRITING_PAUSED)
        assertEquals(listOf(SyncStatus(paused, 1), SyncStatus(paused, 2)), both.map { it.syncStatus })
        assertEquals(revs, phone.world.serverRevs())
        both.forEach { device ->
            assertEquals(0, device.requests.count { it.name == PUSH })
            assertEquals(emptyList(), device.pulls.filter { it > now - 1.hours }, "A pause does not read either")
        }

        server.write("config/sync/pushEnabled", JsonNull)

        timeUntil(10.minutes + 10.seconds) { both.all { it.syncStatus == SYNCED } }
        pass(5.seconds)
        assertAllArrived()
        assertRests()
    }

    /** Its data is gone from the server then, but nothing may be taken from the other device. */
    @Test
    fun an_account_deleted_on_one_device_pauses_the_other_and_keeps_its_data() = twoDevices {
        val names = laptop.world.names()
        phone.killApp()
        phone.world.deleteAccount()

        val deleted = SyncPhase.Paused(SyncPause.ACCOUNT_DELETED)
        timeUntil(1.minutes) { laptop.syncStatus == SyncStatus(deleted, 0) }
        laptop.world.saveStudent("cem", "Cem")
        pass(1.hours)

        assertEquals(SyncStatus(deleted, 1), laptop.syncStatus)
        assertEquals(names + "Cem", laptop.world.names())
        assertEquals(JsonNull, server.read("users/${laptop.world.uid}"), "nothing makes the account again")
    }

    /**
     * The steps of `DeleteAccountUseCase` and `FinishLocalDeletionUseCase`, at any moment of a round: the record stops it, so
     * it neither writes to the account that was emptied nor to the data that is kept or removed here. [stepTime] is what each
     * step takes: with none, the database is changed before the round has noticed anything.
     */
    private fun deletedDuringARound(removesLocalData: Boolean, stepTime: Duration) =
        (1_400..3_600 step 100).forEach { moment ->
            twoDevices {
                val name = "removes: $removesLocalData, at $moment ms, steps of $stepTime"
                val laptopNames = laptop.world.names()
                phone.world.saveStudent("cem", "Cem")
                val phoneNames = phone.world.names()
                pass(moment.milliseconds)

                val record = PendingAccountDeletion(phone.world.uid, removesLocalData, AccountDeletionStage.Online)
                phone.pendingDeletion.value = record
                pass(stepTime)
                phone.requests.clear()
                val requestCount = phone.world.network.requestCount
                phone.world.deleteAccount()
                pass(stepTime)
                phone.world.accounts.signOut()
                phone.pendingDeletion.value = record.copy(stage = AccountDeletionStage.Local)
                pass(stepTime)
                val result = phone.localData.run { if (removesLocalData) removeAll(record.uid) else leaveAccount(record.uid) }
                assertEquals(Some(LocalDataResult.Done), result, name)
                pass(stepTime)
                phone.pendingDeletion.value = null
                pass(1.hours)

                assertEquals(SyncStatus(SyncPhase.Off, waitingChanges = 0), phone.syncStatus, name)
                assertEquals(emptyList(), phone.requests, name)
                assertEquals(requestCount, phone.world.network.requestCount, "$name: the stream is closed too")
                assertEquals(if (removesLocalData) emptySet() else phoneNames, phone.world.names(), name)
                listOf("syncable", "sync_batch", "sync_row", "sync_parked").forEach { table ->
                    assertEquals(emptyList(), phone.world.driver.rows("SELECT * FROM $table"), "$name: $table")
                }
                assertEquals(JsonNull, server.read("users/${phone.world.uid}"), "$name: nothing makes the account again")
                assertEquals(laptopNames, laptop.world.names() - "Cem", name)
                assertEquals(SyncPhase.Paused(SyncPause.ACCOUNT_DELETED), laptop.syncStatus.phase, name)
            }
        }

    @Test
    fun an_account_that_is_deleted_here_during_a_round_takes_no_data_with_it() =
        listOf(Duration.ZERO, 700.milliseconds, 40.seconds).forEach { deletedDuringARound(removesLocalData = false, stepTime = it) }

    @Test
    fun data_that_is_removed_here_during_a_round_is_removed_nowhere_else() =
        listOf(Duration.ZERO, 700.milliseconds, 40.seconds).forEach { deletedDuringARound(removesLocalData = true, stepTime = it) }

    /** Stopped at any moment of a round. What was edited meanwhile waits and goes too. */
    @Test
    fun a_deletion_that_is_cancelled_lets_sync_go_on() = (1_400..3_600 step 200).forEach { moment ->
        twoDevices {
            phone.world.saveStudent("cem", "Cem")
            pass(moment.milliseconds)
            phone.pendingDeletion.value = PendingAccountDeletion(phone.world.uid, removesLocalData = true, AccountDeletionStage.Online)
            pass(Duration.ZERO)
            val requestCount = phone.world.network.requestCount
            phone.world.saveStudent("dana", "Dana")
            pass(1.hours)
            assertEquals(requestCount, phone.world.network.requestCount)

            phone.pendingDeletion.value = null

            timeUntil(5.seconds) { laptop.world.names().containsAll(listOf("Cem", "Dana")) }
            pass(1.minutes)
            assertAllArrived("at $moment ms")
            assertEquals(1L, phone.world.serverRevs()["students~cem"], "sent once")
            assertRests()
        }
    }

    /** The data of an earlier account was removed here and old copies are still left: the account of now syncs all the same. */
    @Test
    fun a_clear_up_that_keeps_failing_does_not_stop_sync() = twoDevices {
        phone.pendingDeletion.value = PendingAccountDeletion("earlier", removesLocalData = true, AccountDeletionStage.Local)
        phone.world.saveStudent("cem", "Cem")
        pass(1.minutes)
        assertEquals(SyncPhase.Off, phone.syncStatus.phase, "Not removed yet: still a question")
        assertTrue("Cem" !in laptop.world.names())

        phone.killApp()
        LocalDataRemovalMark(phone.world.driver).set("earlier")
        phone.openApp()

        timeUntil(5.seconds) { "Cem" in laptop.world.names() }
        pass(1.minutes)
        assertAllArrived()
    }

    /** Neither device can make the whole roster alone, so one of them repairs it after a pull, and then both are at rest. */
    @Test
    fun a_roster_that_two_devices_made_together_is_repaired_once() = twoDevices {
        setOnline(false)
        phone.world.daos.classDao.addMembers("k1", listOf("zoe"), newStudents = listOf(Student("zoe", "Zoe"))).assertWritten()
        laptop.world.daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", classId = "k1")).assertWritten()
        pass(1.minutes)

        setOnline(true)

        pass(2.minutes)
        assertAllArrived()
        both.forEach {
            val roster = it.world.driver.rows("SELECT student_id FROM evaluation_student WHERE evaluation_id = 'e9'")
            assertEquals(setOf<String?>("ben", "e1/s0", "zoe"), roster.map { row -> row["student_id"] }.toSet())
        }
        assertRests()
    }

    /** After everything the engine writes itself: entries frozen and confirmed, rows taken over, own rings. */
    @Test
    fun without_changes_there_is_only_the_fallback() = twoDevices {
        phone.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Renamed")).assertWritten()
        laptop.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        pass(1.minutes)
        assertAllArrived()
        assertRests(6.hours)
    }

    @Test
    fun a_hidden_phone_sends_its_last_change_and_rests_while_the_laptop_goes_on() = twoDevices {
        phone.world.saveStudent("cem", "Cem")
        phone.isVisible.value = false
        timeUntil(3.seconds) { "Cem" in laptop.world.names() }
        phone.requests.clear()
        val before = phone.world.network.requestCount
        laptop.world.saveStudent("dana", "Dana")
        pass(1.hours)
        assertEquals(before, phone.world.network.requestCount)

        phone.isVisible.value = true

        timeUntil(2.seconds) { "Dana" in phone.world.names() }
        pass(1.minutes)
        assertAllArrived()
    }

    /** Killed before and after each request of the round that sends. */
    @Test
    fun an_app_that_is_killed_in_a_round_finishes_the_work_at_the_next_start() = (1..8).forEach { requestCount ->
        listOf(false, true).forEach { isAnswered ->
            twoDevices {
                val name = "killed at $requestCount, answered: $isAnswered"
                phone.world.saveStudent("cem", "Cem")
                killPhoneAt(requestCount, isAnswered)
                pass(1.minutes)
                assertEquals(requestCount, phone.requests.size, name)

                phone.openApp()

                timeUntil(5.seconds) { "Cem" in laptop.world.names() }
                pass(1.minutes)
                assertAllArrived(name)
                assertEquals(1L, phone.world.serverRevs()["students~cem"], "$name: sent once")
                assertRests()
            }
        }
    }

    private fun TwoDevices.killPhoneAt(requestCount: Int, isAnswered: Boolean) {
        val slowly = phone.transport.before
        var isDue = true
        val killIfDue: suspend () -> Unit = {
            if (isDue && phone.requests.size == requestCount) {
                isDue = false
                phone.killApp()
                currentCoroutineContext().ensureActive()
            }
        }
        phone.transport.before = {
            slowly(it)
            if (!isAnswered) killIfDue()
        }
        phone.transport.after = { if (isAnswered) killIfDue() }
    }

    /**
     * Nothing was sent when the data turns out to be an old copy (#117), so nobody may read "Synced", also while the end of the
     * worker of the old device id is still on its way. Only until the new id is there: this account answers it with the same ack.
     */
    @Test
    fun a_copy_found_by_the_ack_never_shows_synced() = twoDevices {
        val ack = mapOf("seq" to 99, "at" to 1, "epoch" to 1).mapValues { JsonPrimitive(it.value) }
        server.write("users/${phone.world.uid}/meta/acks/phone", JsonObject(ack + ("batch" to JsonPrimitive("of-the-original"))))
        phone.ownerDelay = 50.milliseconds
        phone.statuses.clear()

        phone.world.saveStudents(listOf("cem", "dana", "eve"))
        timeUntil(10.seconds) { phone.world.inStore { state.read() }.deviceId != "phone" }

        assertEquals(listOf(SyncStatus(SyncPhase.Syncing, waitingChanges = 3)), phone.statuses.toList())
    }

    /** They try with growing waits, and neither the entries they move nor their refused batches wake anybody. */
    @Test
    fun three_bad_rows_do_not_run_in_a_circle() = twoDevices {
        val bad = listOf("bad-1", "bad-2", "bad-3")
        phone.world.refuseStudents(bad)
        phone.world.saveStudents(bad)
        pass(10.minutes)
        both.forEach { it.requests.clear() }

        pass(1.hours)

        assertTrue(phone.pulls.groupBy { it.inWholeMinutes }.size in 11..13, "${phone.pulls}")
        assertEquals(6 * REQUESTS_OF_AN_IDLE_ROUND, laptop.requests.count { it.name != DEVICE })
        assertEquals(SyncStatus(SyncPhase.Syncing, waitingChanges = 3), phone.syncStatus)

        phone.world.refuseNothing()
        pass(5.minutes + 10.seconds)
        assertAllArrived()
        assertRests()
    }

    /** Both edited it before either knew of the other: one of them wins, on both. */
    @Test
    fun the_same_grade_at_the_same_moment_ends_equal() = twoDevices {
        phone.world.grade(0.3)
        laptop.world.grade(0.6)
        pass(1.minutes)
        assertAllArrived()
        assertEquals(phone.world.gradedPercents(), laptop.world.gradedPercents())
        assertRests()
    }

    /**
     * Each has data of its own and finds an account that nobody has written to. The first batch of the slower one is refused, and
     * the second look of the same round finds the account that the other one has made. Neither waits for the fallback.
     */
    @Test
    fun two_new_devices_that_start_together_end_equal() = twoNewDevices {
        phone.world.storeTeacherData()
        laptop.world.saveStudent("cem", "Cem")
        both.forEach { it.openApp() }

        pass(1.minutes)

        assertAllArrived()
        assertRests()
    }

    /** Edits, deletions and broken lines in any order. Whatever happened, both end equal and rest. */
    @Test
    fun any_order_of_edits_and_broken_lines_ends_equal_and_at_rest() = (1..20).forEach { seed ->
        twoDevices(noticesConnection = seed % 2 == 0) {
            val random = Random(seed)
            repeat(40) { step ->
                val device = both.random(random)
                when (random.nextInt(12)) {
                    0 -> device.world.network.setOnline(false)
                    1 -> device.world.network.setOnline(true)
                    2 -> device.world.network.loseNextAnswer()
                    3 -> device.world.network.dropNextRequest()
                    4 -> device.world.daos.studentDao.deleteStudent("s${random.nextInt(4)}")
                    5 -> device.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Rubric $step")).assertWritten()
                    6 -> device.isVisible.value = !device.isVisible.value
                    7 -> {
                        device.killApp()
                        device.openApp()
                    }
                    8 -> device.world.grade(step / 100.0)
                    else -> device.world.saveStudent("s${random.nextInt(4)}", "Step $step")
                }
                pass(random.nextInt(5_000).milliseconds)
            }
            setOnline(true)
            both.forEach { it.isVisible.value = true }
            pass(15.minutes)
            both.forEach { it.world.dismissNotices() }
            assertAllArrived("seed $seed")
            assertRests()
        }
    }

    /** One small request more than an idle round is a request too many, so the number itself is checked once. */
    @Test
    fun an_idle_round_is_four_requests() = twoDevices {
        pass(20.minutes)
        both.forEach { device ->
            assertEquals(2, device.pulls.size)
            assertEquals(2 * REQUESTS_OF_AN_IDLE_ROUND, device.requests.size)
            assertEquals(2, device.requests.count { it.name == PULL })
        }
    }

    /** The entry wakes nobody, so the other device learns the name with the next round that it makes anyway. */
    @Test
    fun the_devices_know_each_other_by_name() = twoDevices {
        pass(11.minutes)
        both.zip(both.reversed()).forEach { (device, other) ->
            val list = device.world.accountDevices.observe().first()
            val shown = listOfNotNull(list.own) + list.others
            assertEquals(listOf(device, other).map { "Model of ${it.world.deviceId}" }, shown.map { it.name })
        }
        assertAllArrived()
    }

    /** A worker that starts again, as after a deletion that was cancelled, is no new process. */
    @Test
    fun an_entry_goes_out_once_an_hour_and_with_a_new_process() = twoDevices {
        assertEquals(0, phone.requests.count { it.name == DEVICE }, "the first round has sent it")
        phone.pendingDeletion.value = PendingAccountDeletion("another account", removesLocalData = false, AccountDeletionStage.Online)
        pass(1.seconds)
        phone.pendingDeletion.value = null
        pass(5.seconds)
        assertEquals(1, phone.pulls.size, "it syncs again")
        pass(30.minutes)
        assertEquals(0, phone.requests.count { it.name == DEVICE })
        pass(40.minutes)
        assertEquals(1, phone.requests.count { it.name == DEVICE })
        phone.killApp()
        phone.openApp()
        pass(1.minutes)
        assertEquals(2, phone.requests.count { it.name == DEVICE })
    }

    /** Both changed another part. The merge marks the rubric during a pull, which must cost one round and not one after the other. */
    @Test
    fun a_merged_rubric_comes_to_rest() = twoDevices {
        phone.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Phone")).assertWritten()
        laptop.world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(subject = "Laptop")).assertWritten()
        pass(1.minutes)
        assertAllArrived()
        val both = listOf(mapOf("name" to "Phone", "subject" to "Laptop"))
        listOf(phone, laptop).forEach { assertEquals(both, it.world.driver.rows("SELECT name, subject FROM rubric WHERE id = 'r1'")) }
        assertEquals(listOf<String?>("RUBRIC_COMBINED"), noticeKinds(), "on the device that merged")
        assertRests()
        this.both.forEach { it.world.dismissNotices() }
        assertRests()
    }

    private suspend fun TwoDevices.noticeKinds(): List<String?> =
        both.flatMap { it.world.driver.rows("SELECT kind FROM sync_notice") }.map { it["kind"] }

    /** The phone graded a pupil whom the laptop deleted. The list is only for the teacher: writing or ending it sends nothing. */
    @Test
    fun a_notice_wakes_no_device() = twoDevices {
        setOnline(false)
        phone.world.grade(0.4)
        laptop.world.daos.studentDao.deleteStudent("e1/s0").assertWritten()
        pass(1.minutes)
        laptop.world.network.setOnline(true)
        pass(1.minutes)
        phone.world.network.setOnline(true)
        pass(15.minutes)
        assertEquals(listOf<String?>("DELETED_ELSEWHERE"), noticeKinds())
        assertRests()
        both.forEach { it.world.dismissNotices() }
        assertEquals(emptyList(), noticeKinds())
        assertRests()
        assertAllArrived()
    }

    /** The phone brings the class back, and the evaluation that the laptop deleted leaves nothing behind. */
    @Test
    fun a_class_that_is_deleted_and_needed_comes_to_rest() = twoDevices {
        setOnline(false)
        phone.world.daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", classId = "k1")).assertWritten()
        phone.world.grade(0.4)
        laptop.world.daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        laptop.world.daos.classDao.deleteClass("k1").assertWritten()
        pass(1.minutes)
        setOnline(true)
        pass(15.minutes)
        assertEquals(listOf<String?>("CLASS_IS_BACK"), noticeKinds())
        assertRests()
        both.forEach { it.world.dismissNotices() }
        assertAllArrived()
        both.forEach {
            assertEquals(listOf<String?>("e9"), it.world.driver.rows("SELECT id FROM evaluation").map { row -> row["id"] })
            assertEquals(2, it.world.driver.rows("SELECT * FROM class_student WHERE class_id = 'k1'").size)
        }
        assertRests()
    }

    /** The phone knows a grade that the laptop did not: it sends the deletion that nobody else would, once. */
    @Test
    fun an_orphan_is_deleted_and_the_devices_come_to_rest() = twoDevices {
        laptop.killApp()
        phone.world.daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c1a", "l1", 0.5)).assertWritten()
        pass(1.minutes)
        phone.requests.clear()
        laptop.world.daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        assertEquals(PushResult.Done, laptop.world.worker().push())
        laptop.openApp()
        pass(1.minutes)
        both.forEach { it.world.dismissNotices() }
        assertAllArrived()
        assertTrue("deletedAt" in phone.world.serverRow("criterionGrades~e1~ben~c1a"))
        assertRests()
    }
}
