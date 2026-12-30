package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.studentIds
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** When setting up is over (#116): nothing more can be sent, although rows may still be pending. */
class FirstSyncEndTest {
    /** The graded pupil of [storeTeacherData]: a membership, a roster row and a grade wait for it. */
    private val ada = RowKey(SyncCollectionType.Students, persistentListOf("e1/s0"))

    /** The pupil is refused, and these wait for that without an error. */
    private val waitingForAda = listOf("classMembers: PENDING", "criterionGrades: PENDING", "rosterRows: PENDING", "students: FAILED")

    private fun SetupDevice.refuseAda() {
        val key = ServerAccount.encoded(ada)
        world.server.refusesRow = { rowKey, _ -> rowKey == key }
    }

    private suspend fun SetupDevice.entries(): List<String> =
        world.driver.rows("SELECT collection, status FROM syncable").map { "${it["collection"]}: ${it["status"]}" }.sorted()

    private suspend fun SetupDevice.batches(): Int = world.driver.rows("SELECT id FROM sync_batch").size

    @Test
    fun a_refused_row_does_not_hold_setting_up_back_through_the_rows_that_wait_for_it() = setupTest {
        world.storeTeacherData()
        refuseAda()
        openApp()
        settle()

        assertEquals(waitingForAda, entries())
        assertEquals(SyncSetupState.Done, state)
    }

    /** As a device is left that was setting up like this when the app went: the first look after the start ends it. */
    @Test
    fun it_ends_after_a_restart_with_only_waiting_rows_also_offline() = setupTest {
        world.storeTeacherData()
        refuseAda()
        openApp()
        settle()
        killApp()
        world.driver.sql("UPDATE sync_state SET first_sync_done = 0")
        world.network.setOnline(false)

        openApp()

        assertEquals(SyncSetupState.Done, state)
        assertEquals(waitingForAda, entries())
    }

    @Test
    fun offline_at_any_batch_it_goes_on_setting_up_and_ends_when_the_network_is_back() {
        val pushes = pushesWithARefusedRow()
        assertTrue(pushes > 2, "$pushes pushes")
        repeat(pushes) { push ->
            setupTest {
                world.storeTeacherData()
                refuseAda()
                var count = 0
                before = { if (it == "push" && count++ == push) world.network.setOnline(false) }
                openApp()
                pass(10.minutes)

                assertIs<SyncSetupState.SettingUp>(state, "push $push: ${entries()}")

                world.network.setOnline(true)
                settle(limit = 600)
                assertEquals(waitingForAda, entries(), "push $push")
            }
        }
    }

    private fun pushesWithARefusedRow(): Int {
        var count = 0
        setupTest {
            world.storeTeacherData()
            refuseAda()
            openApp()
            settle()
            count = requests.count { it.endsWith(" push") }
        }
        return count
    }

    /** The account has data, so the epoch is stored before the first batch: only the batch itself says that it is not over. */
    @Test
    fun a_batch_in_flight_holds_setting_up_back() = setupTest {
        fill()
        world.storeOtherData()
        openApp()
        val question = question<SyncSetupQuestion.BothHaveData>()
        before = { if (it == "push") awaitCancellation() }

        answer { combine(question) }
        pass()

        assertEquals(1, batches())
        assertTrue(entries().none { it.endsWith("PENDING") }, "everything is in the batch: ${entries()}")
        assertIs<SyncSetupState.SettingUp>(state)
    }

    /** Three rows refused and none accepted is not taken for bad rows: the engine keeps them and comes back. */
    @Test
    fun rows_that_are_tried_again_hold_setting_up_back() = setupTest {
        world.saveStudents(studentIds(3))
        world.server.refusesRow = { rowKey, _ -> rowKey.startsWith("students~") }
        openApp()
        pass(30.minutes)

        assertEquals(List(3) { "students: PENDING" }, entries())
        assertEquals(0, batches())
        assertIs<SyncSetupState.SettingUp>(state)

        world.server.refusesRow = { _, _ -> false }
        settle(limit = 600)
    }

    /** A parked version holds its row back, and that changes neither the number of waiting rows nor the newest entry. */
    @Test
    fun it_ends_when_the_last_row_that_could_be_sent_gets_held() = setupTest {
        world.storeTeacherData()
        refuseAda()
        openApp()
        settle()
        killApp()
        world.driver.sql("UPDATE sync_state SET first_sync_done = 0")
        world.saveStudents(listOf("zoe"))
        openApp(withSync = false)
        assertIs<SyncSetupState.SettingUp>(state)

        val zoe = ServerAccount.encoded(RowKey(SyncCollectionType.Students, persistentListOf("zoe")))
        world.inStore { parkedRows.park(ParkedRow(zoe, rev = 1, source = "{}", ParkReason.REFUSED, appVersion = "7")) }
        pass()

        assertEquals(SyncSetupState.Done, state)
    }

    /** Its built-in scales were deleted before, so there is nothing else to send: no batch arrives and none makes an epoch. */
    private suspend fun SetupDevice.withoutBuiltInScales() = world.inStore { localData.setBuiltInScalesCreated() }

    private suspend fun SetupDevice.epoch(): Long? = world.inStore { state.read().epoch }

    @Test
    fun it_ends_when_the_only_row_of_a_new_account_is_refused() = setupTest {
        withoutBuiltInScales()
        world.saveStudents(listOf("ada"))
        world.server.refusesRow = { _, _ -> true }
        openApp()
        settle()

        assertEquals(listOf("students: FAILED"), entries())
        assertNull(epoch())
    }

    @Test
    fun it_ends_when_the_only_row_of_a_new_account_is_damaged() = setupTest {
        withoutBuiltInScales()
        world.driver.sql("INSERT INTO rubric VALUES ('mode', 'Mode', NULL, 'gs', 'FUTURE', 0, 1, NULL)")
        openApp()
        settle()

        assertEquals(listOf("rubrics: FAILED"), entries())
        assertNull(epoch())
    }

    /** The app stops right after the take-over, and is offline from then on: nothing was tried yet. */
    @Test
    fun a_single_row_that_was_not_sent_yet_holds_setting_up_back() = setupTest {
        withoutBuiltInScales()
        world.saveStudents(listOf("ada"))
        openApp(withSync = false)
        killApp()
        world.network.setOnline(false)
        openApp()
        pass(30.minutes)

        assertEquals(listOf("students: PENDING"), entries())
        assertIs<SyncSetupState.SettingUp>(state)
    }

    /** Without an epoch as well, but the account is not new: a refused row says nothing about what is still to come. */
    @Test
    fun a_full_download_beside_a_refused_row_holds_setting_up_back() = listOf(false, true).forEach { runs ->
        setupTest {
            withoutBuiltInScales()
            world.saveStudents(listOf("ada"))
            openApp(withSync = false)
            killApp()
            world.driver.sql("UPDATE syncable SET status = 'FAILED', last_error = 'REFUSED_UPSERT'")
            if (runs) world.inStore { state.beginOtherEpoch(1) }
            world.network.setOnline(false)
            openApp()

            if (runs) assertIs<SyncSetupState.SettingUp>(state) else assertEquals(SyncSetupState.Done, state)
        }
    }

    /** Another device has made the epoch meanwhile, and its rows are coming: a refused row says nothing about them. */
    @Test
    fun a_download_that_has_begun_goes_on_beside_a_refused_row() = setupTest {
        withoutBuiltInScales()
        world.saveStudents(listOf("ada"))
        openApp(withSync = false)
        killApp()
        world.driver.sql("UPDATE syncable SET status = 'FAILED', last_error = 'REFUSED_UPSERT'")
        world.driver.sql("UPDATE sync_state SET cursor = 5")

        openApp(withSync = false)

        assertIs<SyncSetupState.SettingUp>(state)
    }
}
