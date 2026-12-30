package de.felixlf.gradingscale2.entities.usecases.account

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Online
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class WatchAccountDeletedElsewhereUseCaseTest {
    private val online = OnlineWorld()
    private val device = DeletionDevice(online)
    private val question = PendingAccountDeletion(TEACHER, removesLocalData = false, stage = Local, isDeletedElsewhere = true)
    private val questionsToServer get() = device.calls.count { it.startsWith("login") }

    private fun pausedFor(reason: SyncPause) {
        device.sync.status.value = device.sync.status.value.copy(phase = SyncPhase.Paused(reason))
    }

    private fun watching(
        prepare: (DeletionDevice.App) -> Unit = {},
        block: suspend ReceiveTurbine<Unit>.(TestScope, DeletionDevice.App) -> Unit,
    ) = runTest {
        val app = device.start().also(prepare)
        app.watch().test {
            runCurrent()
            block(this@runTest, app)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `both hints lead to the question, once`() {
        listOf(SyncPause.ACCOUNT_DELETED, SyncPause.SIGN_IN_EXPIRED).forEach { hint ->
            val world = OnlineWorld().apply { logins -= TEACHER }
            val device = DeletionDevice(world)
            runTest {
                device.start().watch().test {
                    runCurrent()
                    expectNoEvents()
                    device.sync.status.value = device.sync.status.value.copy(phase = SyncPhase.Paused(hint))
                    awaitItem()
                    assertEquals(question, device.record)
                    advanceTimeBy(1.hours)
                    expectNoEvents()
                    assertEquals(1, device.calls.count { it.startsWith("login") })
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }
    }

    @Test
    fun `no other state of sync is a hint`() = watching { test, _ ->
        online.logins -= TEACHER
        val others = SyncPause.entries - setOf(SyncPause.ACCOUNT_DELETED, SyncPause.SIGN_IN_EXPIRED)
        val phases = others.map(SyncPhase::Paused) + listOf(SyncPhase.Off, SyncPhase.Synced, SyncPhase.Syncing, SyncPhase.Offline)
        phases.forEach { phase ->
            device.sync.status.value = device.sync.status.value.copy(phase = phase)
            test.advanceTimeBy(2.minutes)
        }

        assertEquals(0, questionsToServer)
        expectNoEvents()
    }

    @Test
    fun `an account that still exists is asked about again after a minute`() = watching { test, _ ->
        pausedFor(SyncPause.ACCOUNT_DELETED)
        test.advanceTimeBy(1.minutes - 1.milliseconds)
        assertEquals(1, questionsToServer)
        assertNull(device.record)

        online.logins -= TEACHER
        test.advanceTimeBy(1.seconds)

        assertEquals(2, questionsToServer)
        awaitItem()
        assertEquals(question, device.record)
    }

    @Test
    fun `an unclear answer never becomes a question`() = watching { test, app ->
        app.accounts.loginAnswer = LoginState.Unclear
        app.accounts.session.value = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))
        pausedFor(SyncPause.SIGN_IN_EXPIRED)
        test.advanceTimeBy(10.minutes)

        expectNoEvents()
        assertNull(device.record)
        assertEquals(AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER)), app.accounts.session.value)
    }

    @Test
    fun `a sign-in that expires while the server is asked does not cut the question off`() = watching { _, app ->
        online.logins -= TEACHER
        app.accounts.whileAskingAboutLogin = {
            app.accounts.session.value = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))
            pausedFor(SyncPause.SIGN_IN_EXPIRED)
        }
        pausedFor(SyncPause.ACCOUNT_DELETED)

        awaitItem()
        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
    }

    @Test
    fun `a question from an earlier start does not come by itself again`() {
        device.record = question
        watching(prepare = { it.accounts.session.value = AccountSession.SignedOut }) { test, _ ->
            test.advanceTimeBy(5.minutes)
            expectNoEvents()
            assertEquals(question, device.record)
        }
    }

    @Test
    fun `a deletion that this device has begun is not asked about`() {
        device.has(Online)
        watching { test, _ ->
            pausedFor(SyncPause.ACCOUNT_DELETED)
            test.advanceTimeBy(5.minutes)
            assertEquals(0, questionsToServer)
        }
    }

    @Test
    fun `a sign-out that failed is tried again without asking the teacher twice`() = watching { test, app ->
        online.logins -= TEACHER
        app.accounts.signOutError = AccountError.Unexpected("sign_out")
        pausedFor(SyncPause.ACCOUNT_DELETED)
        awaitItem()
        assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)

        app.accounts.signOutError = null
        test.advanceTimeBy(1.minutes + 1.seconds)

        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        expectNoEvents()
    }

    /** "Gone" was wrong. The sign-in is the proof, also while the server cannot be asked. */
    @Test
    fun `a new sign-in to the same account takes the question back`() = watching { test, app ->
        app.accounts.loginAnswer = LoginState.Gone
        pausedFor(SyncPause.SIGN_IN_EXPIRED)
        awaitItem()
        assertEquals(question, device.record)
        device.sync.status.value = device.sync.status.value.copy(phase = SyncPhase.Off)
        app.accounts.loginAnswer = LoginState.Unclear

        app.accounts.session.value = FakeTeacherAccount.signedIn(TEACHER)
        test.runCurrent()

        assertNull(device.record)
        assertEquals(TEACHER, device.localData.syncedUid)
        assertEquals(3, device.localData.classes)
    }

    @Test
    fun `a sign-in to another account leaves the question alone`() = watching { test, app ->
        online.logins -= TEACHER
        pausedFor(SyncPause.ACCOUNT_DELETED)
        awaitItem()

        app.accounts.session.value = FakeTeacherAccount.signedIn(OTHER)
        test.advanceTimeBy(5.minutes)

        assertEquals(question, device.record)
        assertEquals(FakeTeacherAccount.signedIn(OTHER), app.accounts.session.value)
    }

    @Test
    fun `a restored sign-in is no new one, only the server can take the question back`() {
        device.record = question
        watching(prepare = { it.accounts.loginAnswer = LoginState.Unclear }) { test, app ->
            assertEquals(question, device.record)

            app.accounts.loginAnswer = LoginState.Exists
            test.advanceTimeBy(1.minutes + 1.seconds)
            assertNull(device.record)
            assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)
        }
    }

    @Test
    fun `after the answer a later account is watched too`() = watching { _, app ->
        online.logins -= TEACHER
        pausedFor(SyncPause.ACCOUNT_DELETED)
        awaitItem()
        app.finish(false)
        assertNull(device.record)

        device.sync.status.value = device.sync.status.value.copy(phase = SyncPhase.Synced)
        app.accounts.session.value = FakeTeacherAccount.signedIn(OTHER)
        device.localData.syncedUid = OTHER
        online.logins -= OTHER
        pausedFor(SyncPause.SIGN_IN_EXPIRED)

        awaitItem()
        assertEquals(question.copy(uid = OTHER), device.record)
    }
}
