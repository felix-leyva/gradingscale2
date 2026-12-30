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
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.collections.immutable.persistentSetOf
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
        assertEquals(Unit.right(), device.start().delete(true, stopping(), proof))

        assertEquals(
            listOf(
                "confirm",
                "store Online",
                "mark",
                "list",
                "retire",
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

            assertEquals(DeleteAccountProblem.NotStarted(error).left(), app.delete(true, stopping(), proof))
        }
        assertEquals(listOf("confirm", "confirm"), device.calls)
        assertNull(device.record)
    }

    @Test
    fun `an account that a development build may not change stays as it is`() = runTest {
        val refused = ConfirmSignInError.Failed(AccountError.NotATestAccount)
        val app = device.start()
        app.accounts.confirmError = refused

        assertEquals(DeleteAccountProblem.NotStarted(refused).left(), app.delete(true, stopping(), proof))

        assertEquals(listOf("confirm"), device.calls)
        assertNull(device.record)
        assertFalse(device.online.isMarked(TEACHER))
        assertEquals(3, device.localData.classes)
        assertNothingDeleted()
    }

    @Test
    fun `a refused proof never says that nothing has changed while a deletion is unfinished`() = runTest {
        listOf(Online, Account, AccountRequested).forEach { stage ->
            val app = device.has(stage).start()
            app.accounts.confirmError = ConfirmSignInError.Cancelled

            val settled = stopping().takeUnless { stage == Online }
            val problem = DeleteAccountProblem.NeedsProof(ConfirmSignInError.Cancelled, settled)
            assertEquals(problem.left(), app.delete(true, stopping(), proof))
            assertEquals(stage, device.record?.stage)
        }
        device.recordDao.readFails = true
        val app = device.start()
        app.accounts.confirmError = ConfirmSignInError.Cancelled
        assertEquals(DeleteAccountProblem.NeedsProof(ConfirmSignInError.Cancelled).left(), app.delete(true, stopping(), proof))
    }

    @Test
    fun `the unfinished deletion of somebody else is not the teacher's`() = runTest {
        val app = device.has(Online, uid = OTHER).start()
        app.accounts.confirmError = ConfirmSignInError.Cancelled

        assertEquals(DeleteAccountProblem.NotStarted(ConfirmSignInError.Cancelled).left(), app.delete(true, stopping(), proof))

        app.accounts.confirmError = null
        assertEquals(Unit.right(), app.delete(true, stopping(), proof))
        assertTrue(device.online.hasData(OTHER) && !device.online.isMarked(OTHER))
    }

    @Test
    fun `without a server nothing begins`() = runTest {
        val problem = device.start(isConfigured = false).delete(false, stopping(), proof).leftOrNull()

        assertTrue(problem is DeleteAccountProblem.NotStarted)
        assertEquals(emptyList(), device.calls)
    }

    @Test
    fun `a record that cannot be stored or read sends nothing`() = runTest {
        device.recordDao.refused += Online
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, stopping(), proof))
        device.recordDao.refused.clear()
        device.localData.fails = true
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, stopping(), proof))
        device.localData.fails = false
        device.recordDao.readFails = true
        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(false, stopping(), proof))

        assertEquals(0, device.network.requestCount)
        assertFalse("deleteAccount" in device.calls)
        assertNothingDeleted()
    }

    @Test
    fun `offline it is unfinished and the account stays`() = runTest {
        device.network.setOnline(false)

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), device.start().delete(false, stopping(), proof))

        assertEquals(Online, device.record?.stage)
        assertFalse("deleteData" in device.calls || "deleteAccount" in device.calls)
        assertNothingDeleted()
    }

    @Test
    fun `data that could not be deleted keeps the account`() = runTest {
        // Confirming is step 0, forgetting an old mark 1, the record 2, the marker 3, the list of shares 4, the sharer 5, the data 6.
        val app = device.start(Interruption(at = 6, Interruption.Kind.FailBefore))

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), app.delete(false, stopping(), proof))

        assertEquals("deleteData", device.calls.last())
        assertTrue(device.online.isMarked(TEACHER))
        assertNothingDeleted()
    }

    @Test
    fun `a stage that is not stored ends the run before the next request`() = runTest {
        listOf(Account, AccountRequested).forEach { stage ->
            val device = DeletionDevice(OnlineWorld())
            device.recordDao.refused += stage

            val problem = device.start().delete(false, stopping(), proof).leftOrNull()

            assertTrue(problem is DeleteAccountProblem.Unfinished, "$stage")
            assertEquals("store $stage", device.calls.last())
            assertTrue(TEACHER in device.online.logins)
        }
    }

    @Test
    fun `from Account on neither marker nor data is asked for`() = runTest {
        listOf(Account, AccountRequested).forEach { stage ->
            val device = DeletionDevice(OnlineWorld()).has(stage)

            assertEquals(Unit.right(), device.start().delete(false, stopping(), null))

            assertEquals(0, device.network.requestCount)
            assertEquals(listOf("store AccountRequested", "deleteAccount", "store Local"), device.calls)
        }
    }

    @Test
    fun `only a clear no of the server takes the request back`() = runTest {
        val cases = listOf(
            Triple(DeleteAccountError.NeedsFreshSignIn, DeleteAccountProblem.NeedsProof(null, stopping()), Account),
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

            assertEquals(problem.left(), app.delete(false, stopping(), null))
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

                assertEquals(DeleteAccountProblem.Unfinished(error).left(), app.delete(true, stopping(), null))
                assertEquals(stage, device.record?.stage)
            }
        }
        device.record = null
        val app = device.start()
        app.accounts.session.value = expired
        val cause = ConfirmSignInError.Failed(AccountError.SessionExpired)
        assertEquals(DeleteAccountProblem.NotStarted(cause).left(), app.delete(true, stopping(), null))
        assertEquals(emptyList(), device.calls)
    }

    @Test
    fun `without a record and a proof only a marked deletion goes on`() = runTest {
        assertEquals(DeleteAccountProblem.NeedsProof(null).left(), device.start().delete(false, stopping(), null))
        device.network.setOnline(false)
        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), device.start().delete(false, stopping(), null))
        assertNull(device.record)
        assertNothingDeleted()

        device.network.setOnline(true)
        device.online.mark(TEACHER)
        assertEquals(Unit.right(), device.start().delete(false, stopping(), null))
        assertFalse(TEACHER in device.online.logins)
    }

    @Test
    fun `the choice of the last tap counts`() = runTest {
        device.has(Account, removes = false).start().delete(true, stopping(), null)
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)
    }

    @Test
    fun `the question about the data of an earlier account is never overwritten`() = runTest {
        listOf(OTHER to proof, OTHER to null, TEACHER to null).forEach { (uid, given) ->
            device.has(Local, removes = true, uid = uid)

            assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), device.start().delete(false, stopping(), given))

            assertEquals(PendingAccountDeletion(uid, true, Local), device.record)
        }
        assertNothingDeleted()
    }

    /** A screen can still offer the deletion that has just succeeded. */
    @Test
    fun `a second call after success points to the data on this device`() = runTest {
        val app = device.start()
        assertEquals(Unit.right(), app.delete(true, stopping(), proof))
        val callsOfFirst = device.calls.toList()

        assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), app.delete(false, stopping(), null))
        app.accounts.confirmError = ConfirmSignInError.Failed(AccountError.NotSignedIn)
        assertEquals(DeleteAccountProblem.EarlierDataFirst.left(), app.delete(false, stopping(), proof))

        assertEquals(callsOfFirst + "confirm", device.calls)
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)
    }

    @Test
    fun `a proof is only good for the account that gave it`() = runTest {
        val app = device.start()
        app.accounts.whileConfirming = { app.accounts.session.value = FakeTeacherAccount.signedIn(OTHER) }

        assertEquals(DeleteAccountProblem.NeedsProof(null).left(), app.delete(true, stopping(), proof))

        assertNull(device.record)
        assertTrue(device.online.hasData(OTHER) && OTHER in device.online.logins)
        assertFalse(device.online.isMarked(OTHER))
        assertNothingDeleted()
    }

    @Test
    fun `a session that ends during the data deletion requests nothing more`() = runTest {
        val app = device.start()
        device.whileDeletingData = { app.accounts.session.value = expired }

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.SessionExpired).left(), app.delete(true, stopping(), proof))

        assertEquals(Account, device.record?.stage)
        assertEquals("store Account", device.calls.last())
        assertTrue(TEACHER in device.online.logins)
    }

    /** "The account is already deleted" was a mistake: a proof is stronger, and nothing may claim that it was deleted. */
    @Test
    fun `an account that was thought gone is deleted from the start`() = runTest {
        device.has(Local)

        assertEquals(Unit.right(), device.start().delete(false, stopping(), proof))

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

            assertEquals(Unit.right(), app.delete(true, stopping(), proof), "round $round")
            assertEquals(LocalDeletionResult.Done, app.finish(true))

            assertEquals(0, device.localData.classes, "round $round")
        }
    }

    @Test
    fun `the items go between the marker and the data, the leftovers after them`() = runTest {
        device.online.share(TEACHER, 1, 2, 3)
        device.online.leftovers += shareId(3)

        assertEquals(Unit.right(), device.start().delete(false, stopping(1, 2), proof))

        val between = device.calls.dropWhile { it != "mark" }.takeWhile { it != "deleteData" }
        assertEquals(listOf("mark", "list", "stop 1", "stop 2", "stop 3", "retire"), between)
        assertEquals(emptySet(), device.online.linesOf(TEACHER))
    }

    @Test
    fun `kept items and leftovers are not asked about`() = runTest {
        device.online.share(TEACHER, 1, 3)
        device.online.leftovers += shareId(3)

        assertEquals(Unit.right(), device.start().delete(false, SharesChoice.Keep, proof))

        val between = device.calls.dropWhile { it != "mark" }.takeWhile { it != "deleteData" }
        assertEquals(listOf("mark", "retire"), between)
        assertEquals(setOf(TEACHER), device.online.retiredSharers)
        assertEquals(setOf(shareId(1), shareId(3)), device.online.linesOf(TEACHER))
        assertEquals(SharesChoice.Keep, device.record?.shares)
    }

    @Test
    fun `without sharing in the build no request about shares is made`() = runTest {
        device.online.share(TEACHER, 1)

        assertEquals(Unit.right(), device.start(offersSharing = false).delete(false, stopping(), proof))

        assertFalse("list" in device.calls || "retire" in device.calls)
    }

    /** Without the login nobody could retire it any more. */
    @Test
    fun `a sharer that was not retired leaves the data and the account`() = runTest {
        val app = device.start(Interruption(at = 5, Interruption.Kind.FailBefore))

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), app.delete(false, stopping(), proof))

        assertEquals("retire", device.calls.last())
        assertNothingDeleted()

        assertEquals(Unit.right(), device.start().delete(false, stopping(), null))
        assertEquals(setOf(TEACHER), device.online.retiredSharers)
    }

    @Test
    fun `without a confirmed marker no request about shares is made`() = runTest {
        device.online.share(TEACHER, 1)
        device.network.setOnline(false)

        assertEquals(DeleteAccountProblem.Unfinished(AccountError.Offline).left(), device.start().delete(false, stopping(1), proof))

        assertFalse("list" in device.calls || "retire" in device.calls)
        assertEquals(setOf(shareId(1)), device.online.linesOf(TEACHER))
    }

    @Test
    fun `an item that was not shown stops the deletion before the data`() = runTest {
        device.online.share(TEACHER, 1)

        val problem = device.start().delete(true, stopping(), proof)

        assertEquals(DeleteAccountProblem.SharesToConfirm(persistentSetOf(shareId(1))).left(), problem)
        assertEquals(Online, device.record?.stage)
        assertFalse("deleteData" in device.calls)
        assertEquals(setOf(shareId(1)), device.online.linesOf(TEACHER))
        assertNothingDeleted()

        assertEquals(Unit.right(), device.start().delete(true, stopping(1), null))
        assertEquals(emptySet(), device.online.linesOf(TEACHER))
    }

    @Test
    fun `an item the server keeps leaves the data and the account, and can be left online`() = runTest {
        device.online.share(TEACHER, 1, 2)
        device.online.held += shareId(1)

        assertEquals(DeleteAccountProblem.SharesNotStopped.left(), device.start().delete(false, stopping(1, 2), proof))
        assertEquals(setOf(shareId(1)), device.online.linesOf(TEACHER))
        assertNothingDeleted()

        assertEquals(Unit.right(), device.start().delete(false, SharesChoice.Keep, null))
        assertEquals(setOf(shareId(1)), device.online.linesOf(TEACHER))
        assertFalse(TEACHER in device.online.logins)
    }

    @Test
    fun `a session that ends or changes after the marker removes nobody's items`() = runTest {
        listOf(AccountSession.SignedOut, expired, FakeTeacherAccount.signedIn(OTHER)).forEach { session ->
            val device = DeletionDevice(OnlineWorld())
            device.online.share(TEACHER, 1)
            device.online.share(OTHER, 2)
            val app = device.start()
            device.whileMarking = { app.accounts.session.value = session }

            val problem = app.delete(false, stopping(1), proof)

            assertEquals(DeleteAccountProblem.Unfinished(AccountError.SessionExpired).left(), problem, "$session")
            assertEquals(setOf(shareId(1)), device.online.linesOf(TEACHER))
            assertEquals(setOf(shareId(2)), device.online.linesOf(OTHER))
            assertFalse("deleteData" in device.calls)
        }
    }

    @Test
    fun `the choice is stored before anything is sent`() = runTest {
        device.network.setOnline(false)

        device.start().delete(false, stopping(1, 2), proof)

        assertEquals(stopping(1, 2), device.record?.shares)
    }

    @Test
    fun `once the data is gone another choice about shares is refused, not ignored`() = runTest {
        listOf(Account, AccountRequested).forEach { stage ->
            listOf(SharesChoice.Keep to stopping(1), stopping(1) to SharesChoice.Keep).forEach { (stored, asked) ->
                val device = DeletionDevice(OnlineWorld()).has(stage)
                device.record = device.record?.copy(shares = stored)

                val problem = device.start().delete(true, asked, null)

                assertEquals(DeleteAccountProblem.SharesSettled(stored).left(), problem)
                assertEquals(emptyList(), device.calls)
                assertEquals(PendingAccountDeletion(TEACHER, false, stage, stored), device.record)
            }
        }
    }

    @Test
    fun `asking for a new sign-in after the data tells that the shares are settled`() = runTest {
        val app = device.start()
        app.accounts.deleteError = DeleteAccountError.NeedsFreshSignIn

        val first = app.delete(false, SharesChoice.Keep, proof)
        assertEquals(DeleteAccountProblem.NeedsProof(null, SharesChoice.Keep).left(), first)

        app.accounts.confirmError = ConfirmSignInError.Cancelled
        val refused = app.delete(false, SharesChoice.Keep, proof)
        assertEquals(DeleteAccountProblem.NeedsProof(ConfirmSignInError.Cancelled, SharesChoice.Keep).left(), refused)
    }

    /** "The account is already deleted" was wrong: the deletion starts again, so the shares are chosen again. */
    @Test
    fun `a deletion that starts again takes a new choice`() = runTest {
        device.online.share(TEACHER, 1)
        device.has(Local)
        device.record = device.record?.copy(shares = SharesChoice.Keep)

        assertEquals(Unit.right(), device.start().delete(false, stopping(1), proof))

        assertEquals(emptySet(), device.online.linesOf(TEACHER))
    }
}
