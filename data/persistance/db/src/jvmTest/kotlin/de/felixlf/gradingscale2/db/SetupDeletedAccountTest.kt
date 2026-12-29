package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** An account that is being deleted is never adopted, and the data here is never replaced by one that is gone (AC-3). */
class SetupDeletedAccountTest {
    private val gone = SyncSetupState.NotNow(SetupObstacle.Paused(SyncPause.ACCOUNT_DELETED))
    private val pending = PendingAccountDeletion("uid-1", removesLocalData = false, AccountDeletionStage.entries.first())

    private fun SetupDevice.markAccount() = world.server.write("accountState/uid-1/deleting", JsonPrimitive(1))

    private suspend fun SetupDevice.assertNothingTaken(before: Map<String, List<Map<String, String?>>>) {
        assertEquals(before, dump())
        assertNull(ownerUid())
    }

    @Test
    fun a_marked_account_is_noticed_before_anything_is_read_from_it() = setupTest {
        world.storeTeacherData()
        markAccount()
        val before = dump()

        openApp()
        pass(30.minutes)

        assertEquals(gone, state)
        assertEquals(listOf("uid-1 account"), requests.take(1))
        assertEquals(emptyList(), requests.filterNot { it == "uid-1 account" || it == "uid-1 config" })
        assertNothingTaken(before)
    }

    @Test
    fun an_account_that_is_marked_between_question_and_answer_takes_nothing() = setupTest {
        fill()
        world.storeOtherData()
        openApp()
        val question = question<SyncSetupQuestion.BothHaveData>()
        markAccount()
        val before = dump()

        assertEquals(SyncSetupAnswer.NotNow, setup.useAccountData(question))
        pass()

        assertEquals(gone, state)
        assertNothingTaken(before)
    }

    @Test
    fun an_account_that_is_marked_while_it_is_read_takes_nothing() = setupTest {
        fill()
        world.storeTeacherData()
        world.storeExtraStudent()
        after = { if (it == "pull") markAccount() }
        val before = dump()

        openApp()
        pass()

        assertEquals(gone, state)
        assertNothingTaken(before)
    }

    @Test
    fun an_epoch_that_changes_while_the_pages_are_read_takes_nothing() = setupTest {
        fill()
        val before = dump()
        after = { if (it == "pull") world.server.write("users/uid-1/meta/epoch", JsonPrimitive(9)) }

        openApp(withSync = false)
        pass()

        assertEquals(SyncSetupState.NotNow(SetupObstacle.TryLater), state)
        assertNothingTaken(before)
    }

    @Test
    fun a_record_of_a_deletion_stops_a_look_that_is_under_way() = setupTest {
        world.storeTeacherData()
        val before = dump()
        after = {
            if (it == "pull") {
                pendingDeletion.value = pending
                delay(1.seconds)
            }
        }

        openApp()
        pass(10.minutes)

        assertEquals(SyncSetupState.Off, state)
        assertNothingTaken(before)
    }

    /** The answer runs apart from what the state follows, so the record is read again right before the transaction. */
    @Test
    fun a_record_that_is_stored_after_the_last_request_of_an_answer_stops_it() = setupTest {
        fill()
        world.storeOtherData()
        openApp(withSync = false)
        val question = question<SyncSetupQuestion.BothHaveData>()
        var accountRequests = 0
        after = { if (it == "account" && ++accountRequests == 2) pendingDeletion.value = pending }
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.useAccountData(question))
        pass()

        assertEquals(SyncSetupState.Off, state)
        assertNothingTaken(before)
    }

    @Test
    fun a_record_that_cannot_be_read_counts_as_a_deletion() = setupTest {
        world.storeTeacherData()
        isRecordUnreadable = true
        val before = dump()

        openApp()
        pass(10.minutes)

        assertEquals(SyncSetupState.Off, state)
        assertEquals(emptyList(), requests)
        assertNothingTaken(before)
    }

    /** One failed read must not switch the first sign-in off until the next start. */
    @Test
    fun a_record_that_can_be_read_again_lets_the_first_sign_in_go_on() = setupTest {
        world.storeTeacherData()
        isRecordUnreadable = true
        openApp()
        assertEquals(SyncSetupState.Off, state)

        isRecordUnreadable = false
        pass(30.seconds)
        settle()

        assertEquals("uid-1", ownerUid())
        assertInSync("uid-1")
    }

    private suspend fun SyncWorld.storeExtraStudent() = with(PushSupport) { saveStudent("extra", "Extra") }
}
