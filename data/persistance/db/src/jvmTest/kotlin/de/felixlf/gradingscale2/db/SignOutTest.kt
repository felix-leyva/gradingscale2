package de.felixlf.gradingscale2.db

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.saveCalculator
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A sign-out with "keep" or "remove", and what the first sign-in makes of the device at the next sign-in (#116, AC-8). */
class SignOutTest {
    private suspend fun SetupDevice.setUp() {
        world.storeTeacherData()
        world.saveCalculator()
        openApp()
        settle()
    }

    private suspend fun SetupDevice.calculatorRows() = world.driver.rows("SELECT * FROM weighted_grade").size

    private suspend fun SetupDevice.hasOldCopiesMark() =
        world.driver.rows("SELECT name FROM sqlite_master WHERE name = 'signed_out_old_copies'").isNotEmpty()

    private fun SetupDevice.deviceEntry(deviceId: String?) = world.server.read("users/uid-1/meta/devices/$deviceId")

    @Test
    fun after_keep_the_same_account_goes_on_without_a_look_and_is_in_the_list_of_devices_again() = setupTest {
        setUp()
        val device = deviceId()
        assertNotEquals(JsonNull, deviceEntry(device))

        signOutOfDevice()
        pass(1.minutes)

        assertEquals(JsonNull, deviceEntry(device))
        assertEquals(SyncSetupState.Off, state)
        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertEquals(1, calculatorRows())
        world.saveStudent("out", "Written while signed out")
        shown.clear()
        accounts.signInAs("uid-1")
        pass(1.minutes)

        assertEquals(listOf<SyncSetupState>(SyncSetupState.Done), shown)
        assertEquals(device, deviceId())
        assertNotEquals(JsonNull, deviceEntry(device))
        assertEquals(3, names("student").size)
        assertInSync("uid-1")
    }

    @Test
    fun after_keep_another_account_is_asked_about_the_data_and_the_old_one_is_not_touched() = setupTest {
        setUp()
        signOutOfDevice()
        world.saveStudent("unsent", "Unsent")
        val before = serverData()

        accounts.signInAs("uid-2")
        pass(1.minutes)

        assertEquals(1, question<SyncSetupQuestion.DataOfOtherAccount>().unsentChanges)
        assertEquals(1, localData.observeUnsentChanges().first(), "the sheet of a sign-out counts the same")
        assertEquals(Some(SignedOutRemoval.Refused), signOutAndRemove("uid-2", confirmedUnsent = 1))
        assertEquals(3, names("student").size)
        assertEquals(before, serverData())
        assertEquals(JsonNull, serverData("uid-2"))
    }

    @Test
    fun after_remove_the_same_account_comes_back_without_a_question_on_a_new_device_id() = setupTest {
        setUp()
        val device = deviceId()
        val before = serverData()

        assertEquals(Some(SignedOutRemoval.Removed), signOutAndRemove())
        // As the clear-up does
        world.scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED).assertWritten()
        pass(1.minutes)

        assertEquals(emptyList(), names("student"))
        assertEquals(0, calculatorRows())
        assertEquals(before, serverData(), "nothing is deleted in the account")
        assertEquals(JsonNull, deviceEntry(device))
        shown.clear()
        accounts.signInAs("uid-1")
        settle()

        assertTrue(shown.none { it is SyncSetupState.Asks })
        assertNotEquals(device, deviceId())
        assertEquals(JsonNull, deviceEntry(device))
        assertNotEquals(JsonNull, deviceEntry(deviceId()))
        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertEquals(before, serverData(), "a download changes nothing in the account")
        assertInSync("uid-1")
    }

    @Test
    fun after_remove_another_account_gets_nothing_of_the_old_one() = setupTest {
        setUp()
        fill("uid-2") { storeOtherData() }
        val before = serverData()

        assertEquals(Some(SignedOutRemoval.Removed), signOutAndRemove())
        accounts.signInAs("uid-2")
        settle()

        assertEquals(listOf("Pia"), names("student"))
        assertInSync("uid-2")
        assertEquals(before, serverData())
    }

    @Test
    fun work_made_after_remove_is_asked_about_like_that_of_any_new_device() = setupTest {
        setUp()
        signOutAndRemove().assertWritten()
        world.storeOtherData()

        accounts.signInAs("uid-1")
        pass(1.minutes)

        val question = question<SyncSetupQuestion.BothHaveData>()
        assertEquals(SetupData.OTHER_DATA to SetupData.TEACHER_DATA, question.here to question.inAccount)
        setup.combine(question)
        settle()
        assertEquals(listOf("Ada", "Ben", "Pia"), names("student"))
        assertInSync("uid-1")
    }

    @Test
    fun old_copies_that_were_left_go_at_a_later_start_and_the_data_of_the_next_sign_in_stays() = setupTest {
        setUp()
        areOldCopiesStuck = true
        signOutAndRemove().assertWritten()
        assertEquals(None, localData.endSignOutRemoval())

        accounts.signInAs("uid-1")
        settle()
        assertTrue(hasOldCopiesMark(), "the take-over is not what removes them")
        val before = dump() - "signed_out_old_copies"
        areOldCopiesStuck = false
        assertEquals(Some(Unit), localData.endSignOutRemoval())
        assertEquals(Some(Unit), localData.endSignOutRemoval())

        assertEquals(1, oldCopyRemovals)
        assertEquals(before, dump())
        assertInSync("uid-1")
    }
}
