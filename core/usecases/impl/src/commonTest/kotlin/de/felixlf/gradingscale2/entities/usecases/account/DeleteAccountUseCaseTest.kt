package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.AccountRequested
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Online
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeleteAccountUseCaseTest {
    private val proof = SignInProof.Google
    private val device = DeletionDevice(OnlineWorld())
    private val expired = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))

    private fun assertNothingDeleted() {
        assertTrue(device.online.hasData(TEACHER))
        assertTrue(TEACHER in device.online.logins)
    }

    @Test
    fun `the sign-in comes first and the account last, and local data waits`() = runTest {
        assertEquals(Unit.right(), device.start().delete(true, proof))

        assertEquals(
            listOf(
                "confirm",
                "store Online",
                "mark",
                "deleteData",
                "store Account",
                "store AccountRequested",
                "deleteAccount",
                "store Local",
            ),
            device.calls,
        )
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)
        assertEquals(3, device.localData.classes)
    }

    @Test
    fun `a refused proof changes nothing and says so`() = runTest {
        listOf(ConfirmSignInError.Cancelled, ConfirmSignInError.Failed(AccountError.WrongCredentials)).forEach { error ->
            val app = device.start()
            app.accounts.confirmError = error

            assertEquals(DeleteAccountProblem.NotStarted(error).left(), app.delete(true, proof))
        }
        assertEquals(listOf("confirm", "confirm"), device.calls)
        assertNull(device.record)
    }

    @Test
    fun `a refused proof never says that nothing has changed while a deletion is unfinished`() = runTest {
        listOf(Online, Account, AccountRequested).forEach { stage ->
            val app = device.has(stage).start()
            app.accounts.confirmError = ConfirmSignInError.Cancelled

            assertEquals(DeleteAccountProblem.NeedsProof(ConfirmSignInError.Cancelled).left(), app.delete(true, proof))
            assertEquals(stage, device.record?.stage)
        }
        device.recordDao.readFails = true
        val app = device.start()
        app.accounts.confirmError = ConfirmSignInError.Cancelled
        assertEquals(DeleteAccountProblem.NeedsProof(ConfirmSignInError.Cancelled).left(), app.delete(true, proof))
    }

    @Test
    fun `the unfinished deletion of somebody else is not the teacher's`() = runTest {
        val app = device.has(Online, uid = OTHER).start()
        app.accounts.confirmError = ConfirmSignInError.Cancelled

        assertEquals(DeleteAccountProblem.NotStarted(ConfirmSignInError.Cancelled).left(), app.delete(true, proof))

        app.accounts.confirmError = null
        assertEquals(Unit.right(), app.delete(true, proof))
        assertTrue(device.online.hasData(OTHER) && !device.online.isMarked(OTHER))
    }

    @Test
    fun `without a server nothing begins`() = runTest {
        val problem = device.start(isConfigured = false).delete(false, proof).leftOrNull()

        assertTrue(problem is DeleteAccountProblem.NotStarted)
        assertEquals(emptyList(), device.calls)
    }

    @Test
    fun `a record that cannot be stored or read sends nothing`() = runTest {
        device.recordDao.refused += Online
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, proof))
        device.recordDao.refused.clear()
        device.localData.fails = true
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, proof))
        device.localData.fails = false
        device.recordDao.readFails = true
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, proof))

        assertEquals(0, device.network.requestCount)
        assertFalse("deleteAccount" in device.calls)
        assertNothingDeleted()
    }

    @Test
    fun `offline it is unfinished and the account stays`() = runTest {
        device.network.setOnline(false)

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), device.start().delete(false, proof))

        assertEquals(Online, device.record?.stage)
        assertFalse("deleteData" in device.calls || "deleteAccount" in device.calls)
        assertNothingDeleted()
    }

    @Test
    fun `data that could not be deleted keeps the account`() = runTest {
        // Confirming is step 0, forgetting an old mark 1, the record 2, the marker 3, the data 4.
        val app = device.start(Interruption(at = 4, Interruption.Kind.FailBefore))

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), app.delete(false, proof))

        assertEquals("deleteData", device.calls.last())
        assertTrue(device.online.isMarked(TEACHER))
        assertNothingDeleted()
    }

    @Test
    fun `a stage that is not stored ends the run before the next request`() = runTest {
        listOf(Account, AccountRequested).forEach { stage ->
            val device = DeletionDevice(OnlineWorld())
            device.recordDao.refused += stage

            val problem = device.start().delete(false, proof).leftOrNull()

            assertTrue(problem is DeleteAccountProblem.Unfinished, "$stage")
            assertEquals("store $stage", device.calls.last())
            assertTrue(TEACHER in device.online.logins)
        }
    }

    @Test
    fun `from Account on neither marker nor data is asked for`() = runTest {
        listOf(Account, AccountRequested).forEach { stage ->
            val device = DeletionDevice(OnlineWorld()).has(stage)

            assertEquals(Unit.right(), device.start().delete(false, null))

            assertEquals(0, device.network.requestCount)
            assertEquals(listOf("store AccountRequested", "deleteAccount", "store Local"), device.calls)
        }
    }

    @Test
    fun `only a clear no of the server takes the request back`() = runTest {
        val cases = listOf(
            Triple(DeleteAccountError.NeedsFreshSignIn, DeleteAccountProblem.NeedsProof(null), Account),
            Triple(
                DeleteAccountError.Refused(AccountError.UserDisabled),
                DeleteAccountProblem.Unfinished(AccountError.UserDisabled),
                Account,
            ),
            Triple(
                DeleteAccountError.Unclear(AccountError.SessionExpired),
                DeleteAccountProblem.Unfinished(AccountError.SessionExpired),
                AccountRequested,
            ),
        )
        cases.forEach { (error, problem, stage) ->
            val app = device.has(Account).start()
            app.accounts.deleteError = error

            assertEquals(problem.left(), app.delete(false, null))
            assertEquals(stage, device.record?.stage)
        }
    }

    /** The login may only be revoked, for example after a new password. */
    @Test
    fun `a missing user proves nothing at any stage`() = runTest {
        listOf(Online, Account, AccountRequested).forEach { stage ->
            listOf(
                AccountSession.SignedOut to AccountError.NotSignedIn,
                expired to AccountError.SessionExpired,
            ).forEach { (session, error) ->
                val app = device.has(stage).start()
                app.accounts.session.value = session

                assertEquals(DeleteAccountProblem.Unfinished(error).left(), app.delete(true, null))
                assertEquals(stage, device.record?.stage)
            }
        }
        device.record = null
        val app = device.start()
        app.accounts.session.value = expired
        val cause = ConfirmSignInError.Failed(AccountError.SessionExpired)
        assertEquals(DeleteAccountProblem.NotStarted(cause).left(), app.delete(true, null))
        assertEquals(emptyList(), device.calls)
    }

    @Test
    fun `without a record and a proof only a marked deletion goes on`() = runTest {
        assertEquals(DeleteAccountProblem.NeedsProof(null).left(), device.start().delete(false, null))
        device.network.setOnline(false)
        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), device.start().delete(false, null))
        assertNull(device.record)
        assertNothingDeleted()

        device.network.setOnline(true)
        device.online.mark(TEACHER)
        assertEquals(Unit.right(), device.start().delete(false, null))
        assertFalse(TEACHER in device.online.logins)
    }

    @Test
    fun `the choice of the last tap counts`() = runTest {
        device.has(Account, removes = false).start().delete(true, null)
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)
    }

    @Test
    fun `the question about the data of an earlier account is never overwritten`() = runTest {
        listOf(OTHER to proof, OTHER to null, TEACHER to null).forEach { (uid, given) ->
            device.has(Local, removes = true, uid = uid)

            assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), device.start().delete(false, given))

            assertEquals(PendingAccountDeletion(uid, true, Local), device.record)
        }
        assertNothingDeleted()
    }

    /** A screen can still offer the deletion that has just succeeded. */
    @Test
    fun `a second call after success points to the data on this device`() = runTest {
        val app = device.start()
        assertEquals(Unit.right(), app.delete(true, proof))
        val callsOfFirst = device.calls.toList()

        assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), app.delete(false, null))
        app.accounts.confirmError = ConfirmSignInError.Failed(AccountError.NotSignedIn)
        assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), app.delete(false, proof))

        assertEquals(callsOfFirst + "confirm", device.calls)
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)
    }

    @Test
    fun `a proof is only good for the account that gave it`() = runTest {
        val app = device.start()
        app.accounts.whileConfirming = { app.accounts.session.value = FakeTeacherAccount.signedIn(OTHER) }

        assertEquals(DeleteAccountProblem.NeedsProof(null).left(), app.delete(true, proof))

        assertNull(device.record)
        assertTrue(device.online.hasData(OTHER) && OTHER in device.online.logins)
        assertFalse(device.online.isMarked(OTHER))
        assertNothingDeleted()
    }

    @Test
    fun `a session that ends during the data deletion requests nothing more`() = runTest {
        val app = device.start()
        device.whileDeletingData = { app.accounts.session.value = expired }

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.SessionExpired).left(), app.delete(true, proof))

        assertEquals(Account, device.record?.stage)
        assertEquals("store Account", device.calls.last())
        assertTrue(TEACHER in device.online.logins)
    }

    /** "The account is already deleted" was a mistake: a proof is stronger, and nothing may claim that it was deleted. */
    @Test
    fun `an account that was thought gone is deleted from the start`() = runTest {
        device.has(Local)

        assertEquals(Unit.right(), device.start().delete(false, proof))

        assertFalse(device.online.hasData(TEACHER) || TEACHER in device.online.logins)
    }

    /** With the mark of the first time the second removal would keep everything and say that it was done. */
    @Test
    fun `the same account can be deleted twice`() = runTest {
        repeat(2) { round ->
            device.online.logins += TEACHER
            device.signIn.uid = TEACHER
            device.localData.classes = 5
            val app = device.start()

            assertEquals(Unit.right(), app.delete(true, proof), "round $round")
            assertEquals(LocalDeletionResult.Done, app.finish(true))

            assertEquals(0, device.localData.classes, "round $round")
        }
    }
}
