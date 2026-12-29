package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.AccountRequested
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Online
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** What is offered, cancelling it, and the teacher's own word that the account is gone. */
@OptIn(ExperimentalCoroutinesApi::class)
class UnfinishedDeletionTest {
    private val device = DeletionDevice(OnlineWorld())

    private fun appWith(stage: AccountDeletionStage, session: AccountSession) =
        device.has(stage).start().also { it.accounts.session.value = session }

    private fun expired(uid: String?) = AccountSession.SignInExpired(uid?.let(FakeTeacherAccount::accountOf))

    @Test
    fun `the server and the record together decide for a signed-in teacher`() = runTest {
        assertNull(device.start().unfinished())

        assertEquals(
            unfinished(removes = true, canCancel = true, shares = stopping()),
            device.has(Online, removes = true).start().unfinished(),
        )
        assertEquals(unfinished(shares = stopping(), isSharesOpen = false), device.has(Account).start().unfinished())
        assertNull(device.has(Online, uid = OTHER).start().unfinished())

        device.online.mark(TEACHER)
        assertEquals(
            unfinished(removes = true, canCancel = false, shares = stopping()),
            device.has(Online, removes = true).start().unfinished(),
        )
        device.record = null
        assertEquals(unfinished(), device.start().unfinished())
    }

    @Test
    fun `without an answer the record decides, and whether it can be cancelled is not known`() = runTest {
        device.online.mark(TEACHER)
        device.network.setOnline(false)

        assertNull(device.start().unfinished())
        assertEquals(
            unfinished(removes = true, canCancel = null, shares = stopping()),
            device.has(Online, removes = true).start().unfinished(),
        )
        assertEquals(Online, device.record?.stage)
        listOf(Account, AccountRequested).forEach {
            assertEquals(unfinished(shares = stopping(), isSharesOpen = false), device.has(it).start().unfinished(), "$it")
        }
    }

    @Test
    fun `a silent server is given up after the patience of the caller, and the record decides`() = runTest {
        device.beforeMarkerAnswer = { awaitCancellation() }
        assertNull(device.start().unfinished(3.seconds))
        assertEquals(3_000, currentTime)

        val app = device.has(Online, removes = true).start()
        val before = device.record
        assertEquals(unfinished(removes = true, canCancel = null, shares = stopping()), app.unfinished(7.seconds))

        assertEquals(10_000, currentTime)
        assertEquals(before, device.record)
    }

    @Test
    fun `an answer within the patience counts`() = runTest {
        device.beforeMarkerAnswer = { delay(2_999) }
        val app = device.has(Online).start()

        assertEquals(unfinished(canCancel = true, shares = stopping()), app.unfinished(3.seconds))
        device.online.mark(TEACHER)
        assertEquals(unfinished(canCancel = false, shares = stopping()), app.unfinished(3.seconds))
    }

    @Test
    fun `a caller that stops waiting is not answered`() = runTest {
        device.beforeMarkerAnswer = { awaitCancellation() }
        val app = device.has(Online).start()
        var isAnswered = false
        val caller = launch {
            app.unfinished(3.seconds)
            isAnswered = true
        }
        advanceTimeBy(1_000)

        caller.cancelAndJoin()

        assertFalse(isAnswered)
        assertEquals(1_000, currentTime)
    }

    @Test
    fun `a tap on cancel waits for a server that answers slowly`() = runTest {
        device.beforeMarkerAnswer = { delay(10_000) }

        assertEquals(CancelDeletionResult.Cancelled, device.has(Online).start().cancel())

        device.online.mark(TEACHER)
        assertEquals(CancelDeletionResult.TooLate, device.has(Online).start().cancel())
    }

    @Test
    fun `a lost sign-in is offered where the teacher may know more`() = runTest {
        val offer = UnfinishedDeletion.SignInLost(TEACHER)
        val expected = listOf(
            Triple(AccountSession.SignedOut, null, offer),
            Triple(expired(TEACHER), offer, offer),
            Triple(expired(null), null, offer),
            Triple(expired(OTHER), null, null),
        )
        expected.forEach { (session, before, requested) ->
            assertEquals(before, appWith(Online, session).unfinished(), "Online $session")
            assertEquals(before, appWith(Account, session).unfinished(), "Account $session")
            assertEquals(requested, appWith(AccountRequested, session).unfinished(), "AccountRequested $session")
        }
    }

    @Test
    fun `the teacher's word is taken only where it is asked for`() = runTest {
        listOf(AccountSession.SignedOut, FakeTeacherAccount.signedIn(TEACHER)).forEach { session ->
            assertEquals(None, appWith(Online, session).confirmGone())
            assertEquals(Online, device.record?.stage)
        }
        listOf(AccountSession.Restoring, FakeTeacherAccount.signedIn(TEACHER)).forEach { session ->
            assertEquals(None, appWith(AccountRequested, session).confirmGone())
            assertEquals(AccountRequested, device.record?.stage)
        }
        assertEquals(None, appWith(Local, expired(TEACHER)).confirmGone())
        device.recordDao.refused += Local
        assertEquals(None, appWith(Account, expired(TEACHER)).confirmGone())
        device.recordDao.refused.clear()

        val app = appWith(Account, expired(TEACHER))
        assertEquals(Some(Unit), app.confirmGone())

        assertEquals(Local, device.record?.stage)
        assertEquals(UnfinishedDeletion.LocalData(TEACHER), app.unfinished())
        assertEquals(3, device.localData.classes)
        device.record = null
        assertEquals(None, app.confirmGone())
    }

    /** §4b.1: the phone began, the laptop finished. */
    @Test
    fun `a deletion that another device finished has a way out`() = runTest {
        val laptop = DeletionDevice(device.online)
        device.has(Online, removes = true)
        laptop.start().delete(false, stopping(), SignInProof.Google)

        val phone = device.start()
        phone.accounts.session.value = expired(TEACHER)
        assertEquals(UnfinishedDeletion.SignInLost(TEACHER), phone.unfinished())
        phone.confirmGone()
        phone.resume()
        assertEquals(3, device.localData.classes)
        assertEquals(LocalDeletionResult.Done, phone.finish(true))

        assertEquals(0, device.localData.classes)
        assertNull(device.record)
    }

    @Test
    fun `cancelling asks the server again`() = runTest {
        assertEquals(CancelDeletionResult.Unknown, device.start().cancel())

        device.has(Online)
        device.network.setOnline(false)
        assertEquals(CancelDeletionResult.Unknown, device.start().cancel())
        device.network.setOnline(true)
        device.recordDao.refused += null
        assertEquals(CancelDeletionResult.Unknown, device.start().cancel())
        assertEquals(Online, device.record?.stage)

        device.recordDao.refused.clear()
        assertEquals(CancelDeletionResult.Cancelled, device.start().cancel())
        assertNull(device.record)

        device.online.mark(TEACHER)
        assertEquals(CancelDeletionResult.TooLate, device.has(Online).start().cancel())
        assertEquals(Online, device.record?.stage)
        listOf(Account, AccountRequested, Local).forEach {
            assertEquals(CancelDeletionResult.TooLate, device.has(it).start().cancel())
            assertEquals(it, device.record?.stage)
        }
    }

    @Test
    fun `a marker that lands after the cancel is found at the next opening`() = runTest {
        device.network.holdNextRequest()
        val app = device.start()
        app.delete(true, stopping(), SignInProof.Google)
        assertEquals(CancelDeletionResult.Cancelled, app.cancel())
        assertNull(app.unfinished())

        device.network.deliverHeld()

        assertEquals(unfinished(), device.start().unfinished())
    }

    @Test
    fun `the stored choice about shares is offered, and only while the online part is open`() = runTest {
        device.has(Online).record = device.record?.copy(shares = SharesChoice.Keep)
        assertEquals(unfinished(canCancel = true, shares = SharesChoice.Keep), device.start().unfinished())

        listOf(Account, AccountRequested).forEach { stage ->
            device.has(stage).record = device.record?.copy(shares = stopping(1))

            assertEquals(unfinished(shares = stopping(1), isSharesOpen = false), device.start().unfinished())
        }
    }
}
