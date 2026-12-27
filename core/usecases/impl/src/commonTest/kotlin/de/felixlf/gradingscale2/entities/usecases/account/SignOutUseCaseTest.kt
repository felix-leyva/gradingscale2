package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.AccountRequested
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SignOutUseCaseTest {
    @Test
    fun `a sign-out never brings a deletion forward`() = runTest {
        AccountDeletionStage.entries.forEach { stage ->
            val device = DeletionDevice(OnlineWorld()).has(stage, removes = true)

            assertEquals(Unit.right(), device.start().signOut())
            val next = device.start()
            next.resume()

            assertEquals(if (stage == AccountRequested) Account else stage, device.record?.stage)
            assertEquals(AccountSession.SignedOut, next.accounts.session.value)
            val offer = next.unfinished()
            assertEquals(if (stage == AccountDeletionStage.Local) UnfinishedDeletion.LocalData(TEACHER) else null, offer)
            assertTrue(TEACHER in device.online.logins)
            assertEquals(3, device.localData.classes)
        }
    }

    @Test
    fun `without a deletion it just signs out`() = runTest {
        val device = DeletionDevice(OnlineWorld())

        assertEquals(Unit.right(), device.start().signOut())

        assertEquals(listOf("signOut"), device.calls)
    }

    @Test
    fun `if the request cannot be taken back the teacher stays signed in`() = runTest {
        val device = DeletionDevice(OnlineWorld()).has(AccountRequested)
        device.recordDao.refused += Account
        val app = device.start()
        assertTrue(app.signOut().isLeft())
        device.recordDao.readFails = true
        assertTrue(app.signOut().isLeft())

        assertIs<AccountSession.SignedIn>(app.accounts.session.value)
        assertTrue("signOut" !in device.calls)
    }

    @Test
    fun `it waits for a running deletion`() = runTest {
        val device = DeletionDevice(OnlineWorld())
        val app = device.start()
        val end = CompletableDeferred<Unit>()
        val deletion = launch { app.deletions.exclusively { end.await() } }
        runCurrent()
        val signOut = launch { app.signOut() }
        deletion.cancel()
        runCurrent()
        assertTrue(device.calls.isEmpty(), "neither the closed window nor the sign-out ends the deletion")

        end.complete(Unit)
        signOut.join()

        assertEquals(listOf("signOut"), device.calls)
    }
}
