package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverDevice.Companion.TEACHER
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HandOverSharesUseCaseTest {
    private fun handOverTest(
        device: HandOverDevice = HandOverDevice(),
        test: suspend TestScope.(HandOverDevice) -> Unit,
    ) = runTest {
        backgroundScope.launch { device.sut() }
        runCurrent()
        test(device)
    }

    private fun TestScope.signedInWithTheData(device: HandOverDevice) {
        device.dataBelongsTo(TEACHER)
        device.signIn()
        runCurrent()
    }

    private suspend fun TestScope.networkReturns(device: HandOverDevice) {
        device.networkReturns.emit(Unit)
        runCurrent()
    }

    @Test
    fun `nothing is given before the data is the account's`() = handOverTest { device ->
        device.signIn()
        runCurrent()
        device.dataBelongsTo(OTHER)
        runCurrent()
        assertEquals(emptyList(), device.shares.calls)

        device.dataBelongsTo(TEACHER)
        runCurrent()

        assertEquals(listOf(TEACHER), device.shares.calls)
    }

    @Test
    fun `the owner alone or another account gives nothing`() = handOverTest { device ->
        device.dataBelongsTo(TEACHER)
        runCurrent()
        device.signIn(OTHER)
        runCurrent()
        device.session.value = AccountSession.SignInExpired(null)
        runCurrent()

        assertEquals(emptyList(), device.shares.calls)
    }

    @Test
    fun `an unconfirmed address waits, Google's flag does not count`() = handOverTest { device ->
        device.dataBelongsTo(TEACHER)
        device.signIn(isConfirmed = false)
        runCurrent()
        assertEquals(emptyList(), device.shares.calls)

        device.signIn(isConfirmed = false, provider = AccountProvider.Google)
        runCurrent()

        assertEquals(listOf(TEACHER), device.shares.calls)
    }

    @Test
    fun `an open deletion of any account gives nothing`() = handOverTest { device ->
        listOf(TEACHER, OTHER).forEach { uid ->
            listOf(AccountDeletionStage.Online, AccountDeletionStage.Account, AccountDeletionStage.Local).forEach { stage ->
                device.recordDao.stored.value = PendingAccountDeletion(uid, removesLocalData = false, stage)
                assertEquals(false, device.step.run(TEACHER), "$uid $stage")
            }
        }
        device.recordDao.readFails = true
        signedInWithTheData(device)

        assertEquals(emptyList(), device.shares.calls)
    }

    @Test
    fun `a record which only repeats a clear-up is no open deletion`() = handOverTest { device ->
        device.recordDao.stored.value = PendingAccountDeletion(OTHER, removesLocalData = true, AccountDeletionStage.Local)
        device.localData.removedFor = OTHER

        signedInWithTheData(device)

        assertEquals(listOf(TEACHER), device.shares.calls)
    }

    @Test
    fun `a marked account receives nothing`() = handOverTest { device ->
        device.online.mark(TEACHER)

        signedInWithTheData(device)
        networkReturns(device)

        assertEquals(emptyList(), device.shares.calls)
    }

    @Test
    fun `without an answer about the marker nothing is given, and a returning network tries again`() = handOverTest { device ->
        device.network.setOnline(false)
        signedInWithTheData(device)
        assertEquals(emptyList(), device.shares.calls)

        device.network.setOnline(true)
        networkReturns(device)

        assertEquals(listOf(TEACHER), device.shares.calls)
    }

    @Test
    fun `once done it is done, until the next sign-in`() = handOverTest { device ->
        signedInWithTheData(device)
        networkReturns(device)
        device.isVisible.value = false
        device.isVisible.value = true
        runCurrent()
        assertEquals(1, device.shares.calls.size)

        device.session.value = AccountSession.SignedOut
        runCurrent()
        device.signIn()
        runCurrent()

        assertEquals(2, device.shares.calls.size)
    }

    @Test
    fun `a new start of the screens does not ask again`() = runTest {
        val device = HandOverDevice()
        val first = backgroundScope.launch { device.sut() }
        signedInWithTheData(device)
        first.cancel()

        backgroundScope.launch { device.sut() }
        runCurrent()

        assertEquals(1, device.shares.calls.size)
    }

    @Test
    fun `a failure and a held item are tried again, on a returning network and when the app is shown`() = handOverTest { device ->
        device.shares.answers += listOf(SharingError.Unreachable.left(), HandOverResult.Partly.right(), HandOverResult.Nothing.right())
        signedInWithTheData(device)
        advanceTimeBy(3_600_000)
        assertEquals(1, device.shares.calls.size, "no timer")

        device.isVisible.value = false
        runCurrent()
        assertEquals(1, device.shares.calls.size)
        device.isVisible.value = true
        runCurrent()
        assertEquals(2, device.shares.calls.size)
        networkReturns(device)
        assertEquals(3, device.shares.calls.size)
        networkReturns(device)

        assertEquals(3, device.shares.calls.size)
    }

    @Test
    fun `a sign-out ends the waiting`() = handOverTest { device ->
        device.shares.answers += SharingError.Unreachable.left()
        signedInWithTheData(device)
        device.session.value = AccountSession.SignedOut
        runCurrent()

        networkReturns(device)

        assertEquals(1, device.shares.calls.size)
    }

    @Test
    fun `a session which ends while a step runs leaves nothing settled`() = handOverTest { device ->
        val gate = CompletableDeferred<Unit>()
        device.shares.gate = gate
        signedInWithTheData(device)
        device.session.value = AccountSession.SignInExpired(null)
        runCurrent()
        gate.complete(Unit)
        runCurrent()

        device.signIn()
        runCurrent()

        assertEquals(2, device.shares.calls.size)
    }

    @Test
    fun `a request on its way is not cut off, and the lock is held for it`() = runTest {
        val device = HandOverDevice()
        val gate = CompletableDeferred<Unit>()
        device.shares.gate = gate
        val caller = backgroundScope.launch { device.sut() }
        signedInWithTheData(device)
        caller.cancel()
        var signedOut = false
        backgroundScope.launch { device.record.exclusively { signedOut = true } }
        runCurrent()
        assertEquals(false, signedOut)

        gate.complete(Unit)
        runCurrent()

        assertEquals(1, device.shares.finished)
        assertTrue(signedOut)
    }

    @Test
    fun `after 30 seconds the lock is free again`() = runTest {
        val device = HandOverDevice()
        device.shares.gate = CompletableDeferred()
        backgroundScope.launch { device.sut() }
        signedInWithTheData(device)
        var signedOut = false
        backgroundScope.launch { device.record.exclusively { signedOut = true } }

        advanceTimeBy(29_999)
        assertEquals(false, signedOut)
        advanceTimeBy(2)

        assertTrue(signedOut)
        assertEquals(0, device.shares.finished)
    }

    @Test
    fun `what was true when it began is looked at again under the lock`() = runTest {
        val device = HandOverDevice()
        val deletion = CompletableDeferred<Unit>()
        backgroundScope.launch { device.record.exclusively { deletion.await() } }
        backgroundScope.launch { device.sut() }
        signedInWithTheData(device)
        device.online.mark(TEACHER)

        deletion.complete(Unit)
        runCurrent()

        assertEquals(emptyList(), device.shares.calls)
    }

    @Test
    fun `the step gives nothing for an account which is not the one of the session and of the data`() = runTest {
        val device = HandOverDevice()
        device.signIn()
        device.dataBelongsTo(OTHER)
        assertEquals(false, device.step.run(TEACHER))
        device.dataBelongsTo(TEACHER)
        device.signIn(OTHER)
        assertEquals(false, device.step.run(TEACHER))

        assertEquals(emptyList(), device.shares.calls)
    }

    @Test
    fun `an owner which cannot be read at first is read again`() = runTest {
        val device = HandOverDevice().apply { ownerFailures = 1 }
        backgroundScope.launch { device.sut() }
        device.dataBelongsTo(TEACHER)
        device.signIn()

        advanceTimeBy(1_000)

        assertEquals(listOf(TEACHER), device.shares.calls)
    }

    @Test
    fun `without sharing it does nothing and ends`() = runTest {
        val device = HandOverDevice(isAvailable = false)
        device.dataBelongsTo(TEACHER)
        device.signIn()

        device.sut()

        assertEquals(emptyList(), device.shares.calls)
    }
}
