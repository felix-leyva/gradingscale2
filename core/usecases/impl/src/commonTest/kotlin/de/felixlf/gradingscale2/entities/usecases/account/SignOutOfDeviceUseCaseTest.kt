package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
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

        assertEquals(DONE, app.signOutOfDevice(SignOutData.Remove(confirmedUnsent = 0)))

        assertEquals(listOf("syncNow", "removeEntry", "signOut", "entryAllowed"), device.calls)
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

            assertEquals(SignOutProblem.UnsentChanges(unsent).left(), app.signOutOfDevice(SignOutData.Remove(confirmed)))

            device.assertStillSignedIn(app)
            assertEquals(listOf("syncNow"), device.calls, "the entry stays too")
        }
    }

    @Test
    fun `as many changes as confirmed go with the data`() = runTest {
        val device = device(unsent = 5)

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove(confirmedUnsent = 5)))

        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `a change made while signing out keeps the data`() = runTest {
        val device = device(unsent = 5)
        val app = device.start()
        app.accounts.whileSigningOut = { device.localData.unsent.value = 6 }

        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove(confirmedUnsent = 5)))

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        device.assertNothingRemoved()
    }

    @Test
    fun `a sign-out that fails removes nothing`() = runTest {
        listOf(SignOutData.Keep, SignOutData.Remove(0)).forEach { data ->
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

        val result = app.signOutOfDevice(SignOutData.Remove(confirmedUnsent = 100))

        assertIs<SignOutProblem.NotSignedOut>(result.leftOrNull())
        device.assertStillSignedIn(app)
    }

    @Test
    fun `a removal that fails leaves the data`() = runTest {
        val device = device()
        val app = device.start()
        app.accounts.whileSigningOut = { device.localData.fails = true }

        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove(0)))

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        device.assertNothingRemoved()
    }

    @Test
    fun `the data of another account stays`() = runTest {
        val device = device()
        device.localData.syncedUid = OTHER

        assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove(0)))

        device.assertNothingRemoved()
    }

    @Test
    fun `data that belongs to nobody stays`() = runTest {
        val device = device(unsent = 2)
        device.localData.syncedUid = null

        assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove(0)))

        device.assertNothingRemoved()
    }

    @Test
    fun `an expired sign-in still names the account, one that cannot be read does not`() = runTest {
        val expired = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))
        listOf(expired to DONE, AccountSession.SignInExpired(account = null) to KEPT).forEach { (session, result) ->
            val device = device()
            val app = device.start()
            app.accounts.session.value = session

            assertEquals(result, app.signOutOfDevice(SignOutData.Remove(0)))

            assertEquals(if (result == DONE) 0 else 3, device.localData.classes)
        }
    }

    @Test
    fun `while an account is being deleted its window owns the data`() = runTest {
        AccountDeletionStage.entries.forEach { stage ->
            val device = device().apply { has(stage, removes = true) }

            assertEquals(KEPT, device.start().signOutOfDevice(SignOutData.Remove(0)), "$stage")

            device.assertNothingRemoved()
        }
    }

    @Test
    fun `a record that only repeats a clear-up is no deletion`() = runTest {
        val device = device().apply { has(AccountDeletionStage.Local, removes = true) }
        device.localData.removedFor = TEACHER

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove(0)))

        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `an unreadable deletion record keeps the data`() = runTest {
        val device = device()
        val app = device.start()
        // Only from now on, or the sign-out itself would refuse
        app.accounts.whileSigningOut = { device.recordDao.readFails = true }
        assertEquals(KEPT, app.signOutOfDevice(SignOutData.Remove(0)))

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
        val caller = async { app.signOutOfDevice(SignOutData.Remove(0)) }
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
        val run = launch { app.signOutOfDevice(SignOutData.Remove(0)) }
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

        assertEquals(DONE, device.start().signOutOfDevice(SignOutData.Remove(0)))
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
