package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/** The account was deleted on another device. A wrong answer may cost a question, never data. */
class AskWhetherAccountIsGoneUseCaseTest {
    private val online = OnlineWorld()
    private val device = DeletionDevice(online)
    private val question = PendingAccountDeletion(TEACHER, removesLocalData = false, stage = Local, isDeletedElsewhere = true)
    private val expired = AccountSession.SignInExpired(FakeTeacherAccount.accountOf(TEACHER))

    private fun deletedElsewhere() = apply { online.logins -= TEACHER }

    @Test
    fun `gone - the question is stored first, then the sign-in ends, and no data goes`() = runTest {
        val app = deletedElsewhere().device.start()

        assertEquals(LoginState.Gone, app.askWhetherGone())

        assertEquals(listOf("login $TEACHER", "store Local", "signOut"), device.calls)
        assertEquals(question, device.record)
        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
        assertEquals(3, device.localData.classes)
        assertEquals(TEACHER, device.localData.syncedUid)
        assertEquals(UnfinishedDeletion.LocalData(TEACHER, isDeletedElsewhere = true), app.unfinished())
    }

    @Test
    fun `an expired sign-in is asked about too`() = runTest {
        val app = deletedElsewhere().device.start().apply { accounts.session.value = expired }

        assertEquals(LoginState.Gone, app.askWhetherGone())
        assertEquals(question, device.record)
        assertEquals(AccountSession.SignedOut, app.accounts.session.value)
    }

    @Test
    fun `an account that exists or an unclear answer changes nothing`() = runTest {
        LoginState.entries.filter { it != LoginState.Gone }.forEach { answer ->
            val app = device.start().apply { accounts.loginAnswer = answer }

            assertEquals(answer, app.askWhetherGone())
            assertNull(device.record)
            assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)
        }
        assertFalse("signOut" in device.calls)
    }

    @Test
    fun `without an account nobody is asked`() = runTest {
        listOf(AccountSession.SignedOut, AccountSession.SignInExpired(null)).forEach { session ->
            val app = device.start().apply { accounts.session.value = session }

            assertEquals(LoginState.Unclear, app.askWhetherGone())
        }
        assertEquals(emptyList(), device.calls)
    }

    @Test
    fun `nothing is stored for data of nobody, of another account or unread`() = runTest {
        deletedElsewhere()
        val changes = listOf<() -> Unit>(
            { device.localData.syncedUid = null },
            { device.localData.syncedUid = OTHER },
            {
                device.localData.syncedUid = TEACHER
                device.localData.fails = true
            },
        )
        changes.forEach { change ->
            change()
            assertEquals(LoginState.Unclear, device.start().askWhetherGone())
            assertNull(device.record)
        }
        assertFalse("signOut" in device.calls)
    }

    @Test
    fun `nothing is stored if the session became another one while the server was asked`() = runTest {
        deletedElsewhere()
        listOf(AccountSession.SignedOut, FakeTeacherAccount.signedIn(OTHER)).forEach { later ->
            val app = device.start()
            app.accounts.whileAskingAboutLogin = { app.accounts.session.value = later }

            assertEquals(LoginState.Unclear, app.askWhetherGone())
            assertNull(device.record)
            assertEquals(later, app.accounts.session.value)
        }
    }

    @Test
    fun `a sign-in completed while the server was asked proves more than its answer`() = runTest {
        val app = deletedElsewhere().device.start().apply { accounts.session.value = expired }
        app.accounts.whileAskingAboutLogin = { app.accounts.session.value = FakeTeacherAccount.signedIn(TEACHER) }

        assertEquals(LoginState.Unclear, app.askWhetherGone())
        assertNull(device.record)
        assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)
    }

    @Test
    fun `an SDK that drops the user during the question changes nothing in the answer`() = runTest {
        val app = deletedElsewhere().device.start()
        app.accounts.whileAskingAboutLogin = { app.accounts.session.value = expired }

        assertEquals(LoginState.Gone, app.askWhetherGone())
        assertEquals(question, device.record)
    }

    @Test
    fun `a deletion of this device keeps its record`() = runTest {
        deletedElsewhere()
        AccountDeletionStage.entries.forEach { stage ->
            val own = PendingAccountDeletion(TEACHER, removesLocalData = true, stage = stage)
            device.record = own

            assertEquals(LoginState.Unclear, device.start().askWhetherGone(), "$stage")
            assertEquals(own, device.record)
        }
        device.record = question.copy(uid = OTHER)
        assertEquals(LoginState.Unclear, device.start().askWhetherGone())
        device.recordDao.readFails = true
        assertEquals(LoginState.Unclear, device.start().askWhetherGone())
        assertFalse("signOut" in device.calls)
    }

    @Test
    fun `without the stored question the sign-in stays`() = runTest {
        deletedElsewhere().device.recordDao.refused += Local

        assertEquals(LoginState.Unclear, device.start().askWhetherGone())
        assertFalse("signOut" in device.calls)
    }

    @Test
    fun `a sign-out that failed is tried again, the question stays the same`() = runTest {
        val app = deletedElsewhere().device.start().apply { accounts.signOutError = AccountError.Unexpected("sign_out") }
        assertEquals(LoginState.Gone, app.askWhetherGone())
        assertEquals(question, device.record)
        assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)

        val next = device.start()
        next.resume()

        assertEquals(AccountSession.SignedOut, next.accounts.session.value)
        assertEquals(question, device.record)
    }

    /** The sign-out takes the lock itself, so somebody else can be signed in when its turn comes. */
    @Test
    fun `nobody else is signed out`() = runTest {
        val app = deletedElsewhere().device.start()
        val other = FakeTeacherAccount.signedIn(OTHER)
        device.recordDao.onStored = { app.accounts.session.value = other }

        app.askWhetherGone()

        assertEquals(question, device.record)
        assertEquals(other, app.accounts.session.value)
        assertFalse("signOut" in device.calls)
    }

    @Test
    fun `a caller who leaves while the question is stored does not stop that`() = runTest {
        val app = deletedElsewhere().device.start()
        val asking = launch { app.askWhetherGone() }
        device.recordDao.onStored = { asking.cancel() }
        asking.join()

        assertEquals(question, device.record)
        device.start().resume()
        assertEquals(question, device.record)
        assertEquals(3, device.localData.classes)
    }

    @Test
    fun `an account that exists after all takes the question back`() = runTest {
        device.record = question
        val app = device.start()
        app.resume()
        assertNull(device.record)
        assertEquals(FakeTeacherAccount.signedIn(TEACHER), app.accounts.session.value)
        assertNull(app.unfinished())
    }

    @Test
    fun `an account that exists clears only that question, and only while it is signed in`() = runTest {
        val own = PendingAccountDeletion(TEACHER, removesLocalData = true, stage = Local)
        device.record = own
        device.start().askWhetherGone()
        assertEquals(own, device.record)

        device.record = question
        val app = device.start()
        app.accounts.loginAnswer = LoginState.Exists
        app.accounts.whileAskingAboutLogin = { app.accounts.session.value = expired }
        app.askWhetherGone()
        assertEquals(question, device.record)
    }

    @Test
    fun `a start without the server keeps the question and the data`() = runTest {
        device.record = question
        device.start().apply { accounts.loginAnswer = LoginState.Unclear }.resume()
        device.start().apply { accounts.session.value = AccountSession.SignedOut }.resume()
        device.start().apply { accounts.session.value = FakeTeacherAccount.signedIn(OTHER) }.resume()

        assertEquals(question, device.record)
        assertEquals(TEACHER, device.localData.syncedUid)
        assertEquals(3, device.localData.classes)
        assertEquals(listOf("login $TEACHER"), device.calls)
    }

    @Test
    fun `the answer ends the question, and a failed one is carried on as given`() = runTest {
        listOf(false, true).forEach { removes ->
            val app = DeletionDevice(OnlineWorld()).apply {
                record = question
                localData.fails = true
            }
            assertEquals(LocalDeletionResult.Failed, app.start().finish(removes))
            assertEquals(question.copy(removesLocalData = removes, isDeletedElsewhere = false), app.record)

            app.localData.fails = false
            assertEquals(LocalDeletionResult.Done, app.start().finish(removes))
            assertNull(app.record)
            assertEquals(if (removes) 0 else 3, app.localData.classes)
        }
    }

    @Test
    fun `a removal is offered only if it is known whether there is data of the old app`() = runTest {
        val overview = GetDeletionOverviewUseCaseImpl(device.localData, device.ownScalesCounter())
        assertEquals(Some(false), overview(TEACHER).map { it.hasOldAppData })
        device.localData.isOldDataUnimported = true
        assertEquals(Some(true), overview(TEACHER).map { it.hasOldAppData })
        device.localData.oldDataFails = true
        assertEquals(None, overview(TEACHER))
    }
}
