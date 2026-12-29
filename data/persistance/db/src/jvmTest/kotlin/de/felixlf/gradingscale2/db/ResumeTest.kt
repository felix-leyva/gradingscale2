package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Signing out and in again with the same account goes on where it was (AC-1); a new take-over starts anew. */
class ResumeTest {
    private suspend fun SetupDevice.setUp() {
        world.storeTeacherData()
        openApp()
        settle()
    }

    private suspend fun SetupDevice.batches() = world.driver.rows("SELECT seq FROM sync_batch").size

    @Test
    fun what_was_not_sent_and_what_is_written_while_signed_out_arrives_once_after_the_same_sign_in() = setupTest {
        setUp()
        val device = deviceId()
        // The batch arrives, its answer is lost, and the network is gone before the next try
        before = { if (it == "push") world.network.loseNextAnswer() }
        after = { if (it == "push") world.network.setOnline(false) }
        world.saveStudent("open", "In an open batch")
        pass(2.seconds)
        assertEquals(1, batches(), "the answer of the batch was lost")
        before = {}
        after = {}
        world.saveStudent("pending", "Pending")
        accounts.signOut()
        pass()
        world.saveStudent("out", "Written while signed out")
        world.network.setOnline(true)

        accounts.signInAs("uid-1")
        pass(1.minutes)

        assertEquals(SyncSetupState.Done, state)
        assertEquals(device, deviceId())
        assertInSync("uid-1")
        assertTrue(names("student").containsAll(listOf("In an open batch", "Pending", "Written while signed out")))
        val laptop = otherDevice()
        laptop.catchUp()
        assertEquals(5, laptop.driver.rows("SELECT * FROM student").size)
    }

    @Test
    fun a_refused_row_is_still_waiting_after_the_same_sign_in_and_arrives_once_it_is_changed() = setupTest {
        setUp()
        world.server.refusesRow = { _, row -> "Refused" in row.toString() }
        world.saveStudent("refused", "Refused")
        pass(1.minutes)
        val refused = unsentRows()
        assertEquals(listOf("FAILED"), refused.map { it["status"] })

        accounts.signOut()
        pass()
        accounts.signInAs("uid-1")
        pass(1.minutes)

        assertEquals(refused, unsentRows())
        world.server.refusesRow = { _, _ -> false }
        world.saveStudent("refused", "Accepted")
        pass(1.minutes)
        assertEquals(emptyList(), unsentRows())
        assertInSync("uid-1")
    }

    private suspend fun SetupDevice.unsentRows() = world.driver.rows("SELECT collection, k1, status FROM syncable")

    @Test
    fun a_take_over_after_a_removal_has_a_new_device_id_whose_first_batch_is_accepted() = setupTest {
        setUp()
        val first = deviceId()
        killApp()
        localData.removeAll("uid-1").assertWritten()

        openApp()
        settle()
        world.saveStudent("fresh", "Fresh")
        pass(1.minutes)

        assertNotEquals(first, deviceId())
        assertEquals(listOf("Ada", "Ben", "Fresh"), names("student"))
        assertInSync("uid-1")
    }
}
