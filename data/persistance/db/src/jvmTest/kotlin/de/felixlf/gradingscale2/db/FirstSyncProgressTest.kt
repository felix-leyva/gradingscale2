package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-7 of #116: what the progress screen of the first sync is told, over real tables and the real engine. */
class FirstSyncProgressTest {
    @Test
    fun a_download_knows_the_total_of_each_group_from_the_start() = setupTest {
        fill()
        openApp()
        settle()

        val progress = progressShown()
        assertTrue(progress.size > 1, "$progress")
        assertTrue(progress.all { it.direction == SetupDirection.Download })
        assertTrue(progress.all { it.totals() == listOf(4, 1, 5, 4) }, "$progress")
        assertNeverGoesBack(progress)
        assertEquals(listOf(0, 0, 0, 0), progress.first().done())
        assertEquals(SyncSetupState.Done, state)
    }

    @Test
    fun an_upload_to_a_new_account_counts_the_shipped_scales_it_creates() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()

        val progress = progressShown()
        assertTrue(progress.all { it.direction == SetupDirection.Upload })
        assertTrue(progress.all { it.totals() == listOf(12, 1, 5, 4) }, "$progress")
        assertNeverGoesBack(progress)
    }

    @Test
    fun an_empty_device_on_a_new_account_shows_nothing_to_do_for_the_other_groups() = setupTest {
        openApp()
        settle()

        val progress = progressShown()
        assertTrue(progress.isNotEmpty())
        assertTrue(progress.all { it.direction == SetupDirection.Upload && it.totals() == listOf(8, 0, 0, 0) }, "$progress")
    }

    @Test
    fun combining_counts_the_rows_of_both_sides() = setupTest {
        fill()
        world.storeOtherData()
        openApp()
        val question = question<SyncSetupQuestion.BothHaveData>()
        answer { combine(question) }
        settle()

        val progress = progressShown()
        assertTrue(progress.all { it.direction == SetupDirection.Combine })
        assertTrue(progress.all { it.totals() == listOf(7, 2, 8, 7) }, "$progress")
        assertNeverGoesBack(progress)
    }

    @Test
    fun a_refused_row_never_counts_as_done_and_does_not_hold_setting_up_back() = setupTest {
        world.storeOtherData()
        // A grade, so that no other row waits for it
        world.server.refusesRow = { rowKey, _ -> rowKey.startsWith("criterionGrades~") }
        openApp()
        settle()

        val last = progressShown().last().parts.single { it.group == SyncGroup.EvaluationsAndGrades }
        assertTrue(last.done < last.total!!, "$last")
        assertEquals(SyncSetupState.Done, state)
    }

    @Test
    fun after_a_restart_during_a_download_no_total_is_known() = setupTest {
        fill()
        // The first page of the download, which comes after the take-over
        before = { if (it == "pull" && ownerUid() != null) dieHere() }
        openApp()
        pass()
        assertTrue(!isRunning)

        before = {}
        openApp()
        settle()

        val progress = progressShown()
        assertTrue(progress.isNotEmpty())
        assertTrue(progress.all { it.direction == SetupDirection.Combine })
        progress.first().parts.forEach { assertNull(it.total) }
        assertNeverGoesBack(progress)
        assertEquals(SyncSetupState.Done, state)
    }

    /** The epoch says that everything has been downloaded, so what still waits is all that is missing. */
    @Test
    fun after_a_restart_with_the_download_done_the_total_is_what_is_done_and_what_waits() = setupTest {
        fill()
        world.storeOtherData()
        openApp()
        val question = question<SyncSetupQuestion.BothHaveData>()
        before = { if (it == "push") dieHere() }
        answer { combine(question) }
        pass()
        assertTrue(!isRunning)

        before = {}
        openApp()
        settle()

        val progress = progressShown()
        assertEquals(listOf<Int?>(7, 2, 8, 7), progress.first().totals(), "$progress")
        assertTrue(progress.all { it.direction == SetupDirection.Combine })
        assertNeverGoesBack(progress)
        assertEquals(SyncSetupState.Done, state)
    }

    private fun SetupDevice.progressShown(): List<FirstSyncProgress> =
        shown.filterIsInstance<SyncSetupState.SettingUp>().map { it.progress }

    private fun FirstSyncProgress.totals() = parts.map { it.total }

    private fun FirstSyncProgress.done() = parts.map { it.done }

    private fun assertNeverGoesBack(progress: List<FirstSyncProgress>) {
        progress.forEach { shown -> shown.parts.forEach { assertTrue(it.done <= (it.total ?: Int.MAX_VALUE), "$shown") } }
        progress.zipWithNext().forEach { (before, after) ->
            assertTrue(before.done().zip(after.done()).all { (one, next) -> next >= one }, "$before then $after")
        }
    }
}
