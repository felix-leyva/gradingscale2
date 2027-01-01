package de.felixlf.gradingscale2.db

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.AcceptedTerms.emptyAccount
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.deleteAccount
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.saveCalculator
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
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

    /** Any yes that a teacher can give. */
    private val yesToAll = SignOutLoss(unsentChanges = Int.MAX_VALUE, isServerUnchecked = true, hasOldAppData = true)

    private suspend fun SetupDevice.assertRefused(problem: SignOutProblem, accepted: SignOutLoss) {
        val before = dump()

        assertEquals(problem.left(), useSignOut(SignOutData.Remove(accepted)))

        assertIs<AccountSession.SignedIn>(accounts.session.value)
        assertEquals(before, dump())
    }

    @Test
    fun the_use_case_removes_what_the_server_has() = setupTest {
        setUp()
        val before = serverData()

        assertEquals(SignOutResult.Done.right(), useSignOut(SignOutData.Remove()))

        assertEquals(AccountSession.SignedOut, accounts.session.value)
        assertEquals(emptyList(), names("student"))
        assertEquals(before, serverData())
        accounts.signInAs("uid-1")
        settle()
        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertInSync("uid-1")
    }

    /** Everything here counts as sent, and the server has nothing any more. */
    @Test
    fun an_account_deleted_on_another_device_removes_nothing_here() = setupTest {
        setUp()
        world.deleteAccount()

        listOf(SignOutLoss(), yesToAll).forEach { assertRefused(SignOutProblem.AccountDeleted, it) }

        assertEquals(0, localData.observeUnsentChanges().first(), "the number does not warn")
    }

    @Test
    fun an_account_whose_deletion_has_only_begun_removes_nothing_here() = setupTest {
        setUp()
        world.server.write("accountState/uid-1/deleting", JsonPrimitive(1))

        assertRefused(SignOutProblem.AccountDeleted, yesToAll)
    }

    @Test
    fun an_account_that_is_empty_or_another_one_without_a_mark_removes_nothing_here() = setupTest {
        setUp()
        // Lower than the known one. A higher one is a restored account, which has the data
        world.server.write("users/uid-1/meta/epoch", JsonPrimitive(0))
        assertRefused(SignOutProblem.NotOnServer, yesToAll)

        world.server.emptyAccount()
        assertRefused(SignOutProblem.NotOnServer, yesToAll)
    }

    @Test
    fun a_server_that_cannot_be_asked_needs_a_yes() = listOf<suspend SetupDevice.() -> Unit>(
        { world.network.setOnline(false) },
        { accounts.token = AccountError.SessionExpired.left() },
        // Also bounded in time: virtual time ends the wait
        { before = { awaitCancellation() } },
    ).forEach { breakLine ->
        setupTest {
            setUp()
            breakLine()

            val loss = SignOutLoss(isServerUnchecked = true)
            assertRefused(SignOutProblem.MayLose(loss), SignOutLoss())
            assertEquals(SignOutResult.Done.right(), useSignOut(SignOutData.Remove(loss)))

            assertEquals(emptyList(), names("student"))
        }
    }

    @Test
    fun a_first_download_that_has_not_ended_cannot_tell_what_the_account_had() = setupTest {
        fill()
        before = { if (it == StoppableTransport.PULL && ownerUid() != null) awaitCancellation() }
        openApp()
        pass(1.minutes)
        assertEquals("uid-1", ownerUid())

        val problem = useSignOut(SignOutData.Remove()).leftOrNull()

        assertTrue(assertIs<SignOutProblem.MayLose>(problem).loss.isServerUnchecked)
    }

    /** Which rows the account no longer has is only known at its end. An emptied account is no new one meanwhile. */
    @Test
    fun a_full_download_that_has_not_ended_cannot_tell_either() = setupTest {
        setUp()
        before = { if (it == StoppableTransport.PULL) awaitCancellation() }
        world.inStore { state.beginOtherEpoch(1) }

        val problem = useSignOut(SignOutData.Remove()).leftOrNull()
        assertTrue(assertIs<SignOutProblem.MayLose>(problem).loss.isServerUnchecked)

        world.server.emptyAccount()
        assertRefused(SignOutProblem.NotOnServer, yesToAll)
    }

    /** The server refuses every row, so there is no epoch on either side, and nothing here has ever counted as sent. */
    @Test
    fun an_account_that_never_took_a_row_is_checked_and_all_rows_count_as_unsent() = setupTest {
        world.server.refusesRow = { _, _ -> true }
        // Without the shipped scales there is one row only, or the engine would go on trying
        world.inStore { localData.setBuiltInScalesCreated() }
        world.saveStudent("ada", "Ada")
        openApp()
        settle()

        assertRefused(SignOutProblem.MayLose(SignOutLoss(unsentChanges = 1)), SignOutLoss())
    }

    @Test
    fun data_of_the_replaced_app_that_was_not_imported_needs_a_yes() = setupTest {
        setUp()
        world.driver.sql("DROP TABLE IF EXISTS old_app_import")
        hasOldApp = true
        val loss = SignOutLoss(hasOldAppData = true)

        assertRefused(SignOutProblem.MayLose(loss), SignOutLoss())
        assertEquals(0, oldCopyRemovals)
        assertEquals(SignOutResult.Done.right(), useSignOut(SignOutData.Remove(loss)))

        assertEquals(1, oldCopyRemovals)
        assertTrue(OldAppImportMarker(world.driver).isSet())
    }

    /** "Use the account's data" only keeps the old data from coming back; nobody was asked about its file. */
    @Test
    fun old_data_that_a_first_sign_in_left_out_needs_a_yes_too() = setupTest {
        hasOldApp = true
        fill()
        world.storeOtherData()
        openApp()
        pass(1.minutes)
        setup.useAccountData(question<SyncSetupQuestion.BothHaveData>())
        settle()
        assertTrue(OldAppImportMarker(world.driver).isSet())

        assertRefused(SignOutProblem.MayLose(SignOutLoss(hasOldAppData = true)), SignOutLoss())
    }

    /** Signing in again right after the sign-out, before the removal ran: the account gives all of it back. */
    @Test
    fun the_same_account_that_signs_in_again_before_the_removal_gets_its_data_back() = setupTest {
        setUp()
        val before = serverData()
        signOutOfDevice()
        accounts.signInAs("uid-1")
        pass()
        world.saveStudent("late", "Late")

        assertEquals(Some(SignedOutRemoval.Refused), localData.removeAfterSignOut("uid-1", 0, losesOldData = false))
        pass(1.minutes)
        val withLate = serverData()
        assertNotEquals(before, withLate)
        assertEquals(Some(SignedOutRemoval.Removed), localData.removeAfterSignOut("uid-1", 0, losesOldData = false))
        world.scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED).assertWritten()
        // The app is still open and signed in: the first sign-in takes over
        pass(1.minutes)
        settle()

        assertEquals(3, names("student").size)
        assertEquals(withLate, serverData(), "nothing is deleted in the account")
        assertInSync("uid-1")
    }
}
