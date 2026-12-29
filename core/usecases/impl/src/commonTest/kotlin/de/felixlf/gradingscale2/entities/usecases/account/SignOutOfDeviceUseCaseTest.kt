package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val DONE = SignOutResult.Done.right()
private val KEPT = SignOutResult.DataKept.right()

private fun mayLose(loss: SignOutLoss) = SignOutProblem.MayLose(loss).left()

@OptIn(ExperimentalCoroutinesApi::class)
class SignOutOfDeviceUseCaseTest {
    private fun device(unsent: Int = 0) = DeletionDevice(OnlineWorld()).apply { localData.unsent.value = unsent }

    private fun DeletionDevice.assertNothingRemoved() {
        assertEquals(3, localData.classes)
        assertEquals("last-scale", preferences.flow.value)
        assertFalse(localData.hasSignOutCopiesLeft)
    }

    private fun DeletionDevice.assertStillSignedIn(app: DeletionDevice.App) {
        assertIs<AccountSession.SignedIn>(app.accounts.session.value)
        assertTrue("signOut" !in calls)
        assertNothingRemoved()
    }

    @Test
    fun `keep signs out and leaves everything, also with changes that are not sent`() = runTest {
        val device = device(unsent = 5)
        device.sync.status.value = SyncStatus(SyncPhase.Offline, waitingChanges = 5)
        val app = device.start()

        assertEquals(DONE, app.signOutOfDevice(SignOutData.Keep))

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        assertEquals(TEACHER, device.localData.syncedUid)
        device.assertNothingRemoved()
        assertEquals(listOf("syncNow", "removeEntry", "signOut", "entryAllowed"), device.calls)
    }

    @Test
    fun `remove takes the data after the sign-out and brings back what the app needs`() = runTest {
        val device = device()
        val app = device.start()

        assertEquals(DONE, app.signOutOfDevice(SignOutData.Remove()))

        assertEquals(listOf("syncNow", "check", "removeEntry", "signOut", "entryAllowed"), device.calls)
        assertEquals(0, device.localData.classes)
        assertNull(device.localData.removedFor, "no mark of a deletion")
        assertTrue(device.scales.builtInScalesCreated)
        assertNull(device.preferences.flow.value)
        assertFalse(device.localData.hasSignOutCopiesLeft)
        assertFalse(device.localData.hasOldCopies)
    }

    @Test
    fun `what was not confirmed keeps the teacher signed in with everything`() = runTest {
        listOf(0 to 1, 0 to 5, 4 to 5).forEach { (confirmed, unsent) ->
            val device = device(unsent)
            device.sync.status.value = SyncStatus(SyncPhase.Offline, waitingChanges = unsent)
            val app = device.start()

            val result = app.signOutOfDevice(SignOutData.Remove(SignOutLoss(unsentChanges = confirmed)))

            assertEquals(mayLose(SignOutLoss(unsentChanges = unsent)), result)

            device.assertStillSignedIn(app)
            assertEquals(listOf("syncNow", "check"), device.calls, "the entry stays too")
        }
    }

    @Test
    fun `as many changes as confirmed go with the data`() = runTest {
        val device = device(unsent = 5)

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove(SignOutLoss(unsentChanges = 5))))

        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `a change made while signing out keeps the data`() = runTest {
        val device = device(unsent = 5)
        val app = device.start()
        app.accounts.whileSigningOut = { device.localData.unsent.value = 6 }

        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove(SignOutLoss(unsentChanges = 5))))

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        device.assertNothingRemoved()
    }

    @Test
    fun `a sign-out that fails removes nothing`() = runTest {
        listOf(SignOutData.Keep, SignOutData.Remove()).forEach { data ->
            val device = device()
            val app = device.start()
            app.accounts.signOutError = AccountError.Offline

            assertEquals(SignOutProblem.NotSignedOut(AccountError.Offline).left(), app.signOutOfDevice(data))

            assertIs<AccountSession.SignedIn>(app.accounts.session.value)
            device.assertNothingRemoved()
            assertEquals("entryAllowed", device.calls.last())
        }
    }

    @Test
    fun `if nobody can tell what would be lost nothing happens`() = runTest {
        val device = device()
        device.localData.unsentFails = true
        val app = device.start()

        val result = app.signOutOfDevice(SignOutData.Remove(SignOutLoss(unsentChanges = 100)))

        assertIs<SignOutProblem.NotSignedOut>(result.leftOrNull())
        device.assertStillSignedIn(app)
    }

    @Test
    fun `a removal that fails leaves the data`() = runTest {
        val device = device()
        val app = device.start()
        app.accounts.whileSigningOut = { device.localData.fails = true }

        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove()))

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        device.assertNothingRemoved()
    }

    @Test
    fun `the data of another account stays`() = runTest {
        val device = device()
        device.localData.syncedUid = OTHER

        assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove()))

        device.assertNothingRemoved()
    }

    /** Agreeing to lose the changes of the other account would change nothing. */
    @Test
    fun `nothing is asked about the data of another account or of a deletion`() = runTest {
        val ofOther = device(unsent = 5).apply { localData.syncedUid = OTHER }
        val inDeletion = device(unsent = 5).apply { has(AccountDeletionStage.Local) }
        listOf(ofOther, inDeletion).forEach { device ->
            device.sync.serverCopy = ServerCopy.AccountDeleted

            assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove()))

            assertTrue("check" !in device.calls)
            device.assertNothingRemoved()
        }
    }

    @Test
    fun `an account that is gone from the server keeps everything here, whatever the teacher agrees to`() = runTest {
        val gone = mapOf(
            ServerCopy.AccountDeleted to SignOutProblem.AccountDeleted,
            ServerCopy.Missing to SignOutProblem.NotOnServer,
        )
        gone.forEach { (copy, problem) ->
            listOf(SignOutLoss(), SignOutLoss(Int.MAX_VALUE, isServerUnchecked = true, hasOldAppData = true)).forEach { accepted ->
                val device = device()
                device.sync.serverCopy = copy
                val app = device.start()

                assertEquals(problem.left(), app.signOutOfDevice(SignOutData.Remove(accepted)))

                device.assertStillSignedIn(app)
            }
        }
    }

    @Test
    fun `keep does not ask the server`() = runTest {
        val device = device()
        device.sync.serverCopy = ServerCopy.AccountDeleted

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Keep))

        assertTrue("check" !in device.calls)
    }

    @Test
    fun `everything that can be lost is named at once, and needs a yes to each part`() = runTest {
        val device = device(unsent = 2)
        device.sync.serverCopy = ServerCopy.Unknown
        device.localData.isOldDataUnimported = true
        val app = device.start()
        val loss = SignOutLoss(unsentChanges = 2, isServerUnchecked = true, hasOldAppData = true)

        listOf(SignOutLoss(), loss.copy(unsentChanges = 1), loss.copy(isServerUnchecked = false), loss.copy(hasOldAppData = false))
            .forEach { accepted ->
                assertEquals(mayLose(loss), app.signOutOfDevice(SignOutData.Remove(accepted)), "$accepted")
                device.assertStillSignedIn(app)
            }

        assertEquals(DONE, app.signOutOfDevice(SignOutData.Remove(loss)))
        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `a yes to more than is lost now is enough`() = runTest {
        val accepted = SignOutLoss(unsentChanges = 5, isServerUnchecked = true, hasOldAppData = true)

        assertEquals(DONE, device(unsent = 3).start().signOutOfDevice(SignOutData.Remove(accepted)))
    }

    @Test
    fun `old data that turns up while signing out keeps the data`() = runTest {
        val device = device()
        val app = device.start()
        app.accounts.whileSigningOut = { device.localData.isOldDataUnimported = true }

        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove()))

        device.assertNothingRemoved()
    }

    @Test
    fun `if nobody can tell whether old data is left nothing happens`() = runTest {
        val device = device()
        device.localData.oldDataFails = true
        val app = device.start()

        assertIs<SignOutProblem.NotSignedOut>(app.signOutOfDevice(SignOutData.Remove()).leftOrNull())

        device.assertStillSignedIn(app)
    }

    /** The teacher agreed to 2: what counts is the number after the wait, and after the server was asked. */
    @Test
    fun `the number of unsent changes can change while it waits`() = runTest {
        listOf(0 to DONE, 2 to DONE, 3 to mayLose(SignOutLoss(unsentChanges = 3))).forEach { (unsentLater, result) ->
            val whileSending = device(unsent = 2)
            whileSending.sync.status.value = SyncStatus(SyncPhase.Syncing, waitingChanges = 2)
            launch {
                delay(2.seconds)
                whileSending.localData.unsent.value = unsentLater
                whileSending.sync.status.value = SyncStatus(SyncPhase.Synced, waitingChanges = 0)
            }
            val whileChecking = device(unsent = 2)
            whileChecking.sync.whileChecking = { whileChecking.localData.unsent.value = unsentLater }

            listOf(whileSending, whileChecking).forEach { device ->
                val app = device.start()
                assertEquals(result, app.signOutOfDevice(SignOutData.Remove(SignOutLoss(unsentChanges = 2))), "$unsentLater")
                if (result != DONE) device.assertStillSignedIn(app)
            }
        }
    }

    @Test
    fun `data that belongs to nobody stays`() = runTest {
        val device = device(unsent = 2)
        device.localData.syncedUid = null

        assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove()))

        device.assertNothingRemoved()
    }

    @Test
    fun `an expired sign-in still names the account, one that cannot be read does not`() = runTest {
        val expired = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))
        listOf(expired to DONE, AccountSession.SignInExpired(account = null) to KEPT).forEach { (session, result) ->
            val device = device()
            val app = device.start()
            app.accounts.session.value = session

            assertEquals(result, app.signOutOfDevice(SignOutData.Remove()))

            assertEquals(if (result == DONE) 0 else 3, device.localData.classes)
        }
    }

    @Test
    fun `while an account is being deleted its window owns the data`() = runTest {
        AccountDeletionStage.entries.forEach { stage ->
            val device = device().apply { has(stage, removes = true) }

            assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove()), "$stage")

            device.assertNothingRemoved()
        }
    }

    @Test
    fun `a record that only repeats a clear-up is no deletion`() = runTest {
        val device = device().apply { has(AccountDeletionStage.Local, removes = true) }
        device.localData.removedFor = TEACHER

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove()))

        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `an unreadable deletion record keeps the data`() = runTest {
        val device = device()
        val app = device.start()
        // Only from now on, or the sign-out itself would refuse
        app.accounts.whileSigningOut = { device.recordDao.readFails = true }
        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove()))

        device.assertNothingRemoved()
    }

    private fun TestScope.timeOf(status: SyncStatus, change: suspend TestScope.(DeletionDevice) -> Unit = {}): DeletionDevice {
        val device = device()
        device.sync.status.value = status
        val app = device.start()
        launch { app.signOutOfDevice(SignOutData.Keep) }
        launch { change(device) }
        return device
    }

    @Test
    fun `it waits for what is on its way, ten seconds at most`() = runTest {
        val device = timeOf(SyncStatus(SyncPhase.Syncing, waitingChanges = 2))
        advanceTimeBy(9.9.seconds)
        runCurrent()
        assertTrue("signOut" !in device.calls)

        advanceTimeBy(0.2.seconds)
        runCurrent()
        assertTrue("signOut" in device.calls)
    }

    @Test
    fun `it signs out as soon as all is sent`() = runTest {
        val device = timeOf(SyncStatus(SyncPhase.Syncing, waitingChanges = 2)) { device ->
            delay(2.seconds)
            device.sync.status.value = SyncStatus(SyncPhase.Syncing, waitingChanges = 0)
        }
        advanceTimeBy(2.1.seconds)
        runCurrent()

        assertTrue("signOut" in device.calls)
    }

    @Test
    fun `it does not wait while nothing can arrive`() = runTest {
        listOf(SyncPhase.Off, SyncPhase.Offline, SyncPhase.Synced, SyncPhase.Paused(SyncPause.WRITING_PAUSED)).forEach { phase ->
            val device = device()
            device.sync.status.value = SyncStatus(phase, waitingChanges = 2)
            val start = currentTime

            device.start().signOutOfDevice(SignOutData.Keep)

            assertEquals(start, currentTime, "$phase")
        }
    }

    @Test
    fun `a closed window does not stop it half way`() = runTest {
        val device = device()
        val app = device.start()
        val isSigningOut = CompletableDeferred<Unit>()
        val goOn = CompletableDeferred<Unit>()
        app.accounts.whileSigningOut = {
            isSigningOut.complete(Unit)
            goOn.await()
        }
        val caller = async { app.signOutOfDevice(SignOutData.Remove()) }
        isSigningOut.await()
        caller.cancel()
        goOn.complete(Unit)
        caller.join()

        assertEquals(0, device.localData.classes)
        assertNull(app.accounts.session.value.signedInUid)
    }

    @Test
    fun `a stop between the sign-out and the removal keeps everything for the next time`() = runTest {
        val device = device()
        // The only interruptible write of this flow is the removal itself
        val app = device.start(Interruption(at = 0, Interruption.Kind.StopBefore))
        val run = launch { app.signOutOfDevice(SignOutData.Remove()) }
        run.join()

        val next = device.start()
        next.resume()

        assertEquals(AccountSession.SignedOut, next.accounts.session.value)
        assertEquals(TEACHER, device.localData.syncedUid)
        device.assertNothingRemoved()
    }

    @Test
    fun `old copies that stay are removed at a later start`() = runTest {
        val device = device()
        device.localData.oldCopiesFail = true

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove()))
        assertTrue(device.localData.hasSignOutCopiesLeft)
        device.start().resume()
        assertTrue(device.localData.hasSignOutCopiesLeft)

        device.localData.oldCopiesFail = false
        device.start().resume()

        assertFalse(device.localData.hasSignOutCopiesLeft)
        assertFalse(device.localData.hasOldCopies)
    }

    @Test
    fun `the number of unsent changes is the one of the data`() = runTest {
        val device = device(unsent = 4)

        assertEquals(4, GetUnsentChangesUseCaseImpl(device.localData)().first())
    }
}
