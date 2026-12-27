package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.AccountRequested
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Online
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ResumeDeletionUseCaseTest {
    private fun expired(uid: String?) = AccountSession.SignInExpired(uid?.let(FakeTeacherAccount::accountOf))

    private suspend fun stageAfter(stage: AccountDeletionStage, session: AccountSession): AccountDeletionStage? {
        val device = DeletionDevice(OnlineWorld()).has(stage, removes = true)
        val app = device.start()
        app.accounts.session.value = session
        app.resume()
        assertEquals(3, device.localData.classes)
        return device.record?.stage
    }

    @Test
    fun `no missing user counts as a deleted account`() = runTest {
        val sessions = listOf(AccountSession.SignedOut, expired(TEACHER), expired(null), FakeTeacherAccount.signedIn(TEACHER))
        AccountDeletionStage.entries.forEach { stage ->
            sessions.forEach { assertEquals(stage, stageAfter(stage, it), "$stage $it") }
        }
    }

    @Test
    fun `another account ends all but the question about this device`() = runTest {
        listOf(FakeTeacherAccount.signedIn(OTHER), expired(OTHER)).forEach { session ->
            listOf(Online, Account, AccountRequested).forEach { assertNull(stageAfter(it, session), "$it") }
            assertEquals(Local, stageAfter(Local, session))
        }
    }

    @Test
    fun `it waits for the restored session, but not for the part on this device`() = runTest {
        val device = DeletionDevice(OnlineWorld()).has(AccountRequested)
        val app = device.start()
        app.accounts.session.value = AccountSession.Restoring
        val resume = launch { app.resume() }
        runCurrent()
        assertTrue(resume.isActive)
        app.accounts.session.value = FakeTeacherAccount.signedIn(OTHER)
        resume.join()
        assertNull(device.record)

        app.accounts.session.value = AccountSession.Restoring
        device.has(Local)
        app.resume()
        assertNull(device.record)
        assertNull(device.localData.syncedUid)
    }

    @Test
    fun `without a record it does not wait`() = runTest {
        val app = DeletionDevice(OnlineWorld()).start()
        app.accounts.session.value = AccountSession.Restoring

        app.resume()
    }
}
