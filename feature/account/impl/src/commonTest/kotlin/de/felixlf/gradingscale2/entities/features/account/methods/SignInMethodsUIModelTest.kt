package de.felixlf.gradingscale2.entities.features.account.methods

import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.googleMethod
import de.felixlf.gradingscale2.entities.features.account.common.passwordMethod
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SignInMethodsUIModelTest {
    private val signedIn = AccountSession.SignedIn(testAccount(), survivesRestart = true)

    private fun service(vararg added: Method = arrayOf(Method.Google), canAddGoogle: Boolean = true) =
        FakeAccountService(initial = signedIn, canSignInWithGoogle = true, canAddGoogle = canAddGoogle).apply {
            methods = persistentListOf(*added.map { if (it == Method.Google) googleMethod else passwordMethod }.toTypedArray())
        }

    private enum class Method { Google, Password }

    private fun TestScope.model(service: FakeAccountService) = SignInMethodsUIModelImpl(
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        accountService = service,
    )

    private fun TestScope.opened(service: FakeAccountService, entry: SignInMethodsEntry = SignInMethodsEntry.List) =
        model(service).apply { sendCommand(SignInMethodsCommand.Open(entry)) }

    private val SignInMethodsUIModel.state get() = uiState.value

    private fun SignInMethodsUIModel.added() = state.methods.map { it.provider }

    @Test
    fun `opening reads the ways once`() = runTest {
        val service = service()
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.Open(SignInMethodsEntry.AddPassword))

        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals("teacher@example.com", sut.state.address)
        assertEquals(listOf("methods"), service.calls)
    }

    @Test
    fun `opened to add a password it starts on the password`() = runTest {
        assertEquals(SignInMethodsStep.AddPassword, opened(service(), SignInMethodsEntry.AddPassword).state.step)
    }

    @Test
    fun `opened to add a password which is there already it shows the list`() = runTest {
        val sut = opened(service(Method.Google, Method.Password), SignInMethodsEntry.AddPassword)

        assertEquals(SignInMethodsStep.List, sut.state.step)
    }

    @Test
    fun `opened to add Google it asks for the tap, which a browser needs`() = runTest {
        val service = service(Method.Password)
        val sut = opened(service, SignInMethodsEntry.AddGoogle)

        assertEquals(SignInMethodsNotice.TapToAddGoogle, sut.state.notice)
        assertEquals(listOf("methods"), service.calls)
    }

    @Test
    fun `an unreadable list shows no ways and can be read again`() = runTest {
        val service = service().apply { methodsError = AccountError.Offline }
        val sut = opened(service)

        assertEquals(SignInMethodsStep.Unreadable, sut.state.step)
        assertEquals(SignInMethodsError.Change(ChangeSignInError.Failed(AccountError.Offline)), sut.state.error)

        service.methodsError = null
        sut.sendCommand(SignInMethodsCommand.Retry)

        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertNull(sut.state.error)
    }

    @Test
    fun `nobody signed in reads nothing`() = runTest {
        val service = FakeAccountService()

        val sut = opened(service)

        assertEquals(SignInMethodsStep.Unreadable, sut.state.step)
        assertEquals(emptyList<String>(), service.calls)
    }

    @Test
    fun `a new password has 8 characters or more`() = runTest {
        val service = service()
        val sut = opened(service, SignInMethodsEntry.AddPassword)

        sut.sendCommand(SignInMethodsCommand.SubmitPassword(""))
        assertEquals(SignInMethodsError.MissingPassword, sut.state.error)
        sut.sendCommand(SignInMethodsCommand.SubmitPassword("1234567"))
        assertEquals(SignInMethodsError.ShortPassword, sut.state.error)
        assertEquals(emptyList<String>(), service.passwords)

        sut.sendCommand(SignInMethodsCommand.SubmitPassword("12345678"))

        assertEquals(listOf("12345678"), service.passwords)
        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals(listOf(AccountProvider.Google, AccountProvider.Password), sut.added())
        assertNull(sut.state.error)
    }

    @Test
    fun `a refused password stays on its step`() = runTest {
        val errors = listOf(
            ChangeSignInError.EmailNotConfirmed,
            ChangeSignInError.UsedByAnotherAccount,
            ChangeSignInError.Failed(AccountError.WeakPassword),
        )
        val service = service()
        val sut = opened(service, SignInMethodsEntry.AddPassword)
        errors.forEach { error ->
            service.changeError = error

            sut.sendCommand(SignInMethodsCommand.SubmitPassword("12345678"))

            assertEquals(SignInMethodsStep.AddPassword, sut.state.step)
            assertEquals(SignInMethodsError.Change(error), sut.state.error)
        }
    }

    @Test
    fun `Google is added from the list, and a closed page says nothing`() = runTest {
        val service = service(Method.Password).apply { changeError = ChangeSignInError.Cancelled }
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.AddGoogle)
        assertNull(sut.state.error)
        assertEquals(listOf(AccountProvider.Password), sut.added())

        service.changeError = null
        sut.sendCommand(SignInMethodsCommand.AddGoogle)

        assertEquals(listOf(AccountProvider.Password, AccountProvider.Google), sut.added())
    }

    @Test
    fun `Google is not asked for where it cannot be added`() = runTest {
        val service = service(Method.Password, canAddGoogle = false)
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.AddGoogle)

        assertEquals(listOf("methods"), service.calls)
    }

    @Test
    fun `while a call runs other taps are ignored`() = runTest {
        val service = service(Method.Password)
        val sut = opened(service)
        service.gate = CompletableDeferred()

        sut.sendCommand(SignInMethodsCommand.AddGoogle)
        sut.sendCommand(SignInMethodsCommand.AddGoogle)
        sut.sendCommand(SignInMethodsCommand.ShowAddPassword)

        assertEquals(true, sut.state.isBusy)
        assertEquals(listOf("methods", "addGoogle"), service.calls)
        service.gate?.complete(Unit)
    }

    @Test
    fun `a removal takes a second tap`() = runTest {
        val service = service(Method.Google, Method.Password)
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.Remove)
        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        assertEquals(SignInMethodsStep.ConfirmRemoval(AccountProvider.Password), sut.state.step)
        assertEquals(listOf("methods"), service.calls)

        sut.sendCommand(SignInMethodsCommand.Remove)

        assertEquals(listOf(AccountProvider.Google), sut.added())
        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals(listOf("methods", "remove Password"), service.calls)
    }

    @Test
    fun `the last way is not even asked about`() = runTest {
        val sut = opened(service())

        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Google))

        assertEquals(SignInMethodsStep.List, sut.state.step)
    }

    @Test
    fun `a removal answered with the old list is read again`() = runTest {
        val service = service(Method.Google, Method.Password).apply { isRemovalAnsweredWithOldList = true }
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        sut.sendCommand(SignInMethodsCommand.Remove)

        assertEquals(listOf(AccountProvider.Google), sut.added())
        assertEquals(listOf("methods", "remove Password", "methods"), service.calls)
    }

    @Test
    fun `a way removed elsewhere meanwhile updates the list`() = runTest {
        val service = service(Method.Google, Method.Password)
        val sut = opened(service)
        service.methods = persistentListOf(passwordMethod)
        service.changeError = ChangeSignInError.LastMethod

        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        sut.sendCommand(SignInMethodsCommand.Remove)

        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals(listOf(AccountProvider.Password), sut.added())
        assertEquals(SignInMethodsError.Change(ChangeSignInError.LastMethod), sut.state.error)
    }

    @Test
    fun `an old sign-in is confirmed first, then the change takes another tap`() = runTest {
        val service = service(Method.Google, Method.Password).apply { changeError = ChangeSignInError.NeedsFreshSignIn }
        val sut = opened(service)
        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        sut.sendCommand(SignInMethodsCommand.Remove)
        assertEquals(SignInMethodsStep.ConfirmSignIn, sut.state.step)
        assertNull(sut.state.error)

        service.confirmResult = ConfirmSignInError.Failed(AccountError.WrongCredentials).left()
        sut.sendCommand(SignInMethodsCommand.ConfirmWithPassword("wrong"))
        assertEquals(SignInMethodsStep.ConfirmSignIn, sut.state.step)
        assertEquals(SignInMethodsError.Confirm(ConfirmSignInError.Failed(AccountError.WrongCredentials)), sut.state.error)

        service.confirmResult = ConfirmSignInError.Cancelled.left()
        sut.sendCommand(SignInMethodsCommand.ConfirmWithGoogle)
        assertNull(sut.state.error)
        assertEquals(SignInMethodsStep.ConfirmSignIn, sut.state.step)

        service.confirmResult = arrow.core.Either.Right(Unit)
        sut.sendCommand(SignInMethodsCommand.ConfirmWithGoogle)

        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals(SignInMethodsNotice.ConfirmedTryAgain, sut.state.notice)
        assertEquals(listOf(AccountProvider.Google, AccountProvider.Password), sut.added())
        assertEquals(1, service.calls.count { it == "remove Password" })
    }

    @Test
    fun `an empty password confirms nothing`() = runTest {
        val service = service(Method.Password).apply { changeError = ChangeSignInError.NeedsFreshSignIn }
        val sut = opened(service)
        sut.sendCommand(SignInMethodsCommand.AddGoogle)

        sut.sendCommand(SignInMethodsCommand.ConfirmWithPassword(""))

        assertEquals(SignInMethodsError.MissingPassword, sut.state.error)
        assertEquals(listOf("methods", "addGoogle"), service.calls)
    }

    @Test
    fun `every change names the account that is shown`() = runTest {
        val service = service()
        val sut = opened(service, SignInMethodsEntry.AddPassword)
        // Another tab signs in somebody else after the screen was filled
        service.session.value = AccountSession.SignedIn(testAccount().copy(uid = "uid-2"), survivesRestart = true)

        sut.sendCommand(SignInMethodsCommand.SubmitPassword("12345678"))
        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        sut.sendCommand(SignInMethodsCommand.Remove)

        assertEquals(listOf("uid-1", "uid-1"), service.changedUids)
    }

    @Test
    fun `an account that is gone takes its list off the screen`() = runTest {
        val service = service(Method.Password).apply { changeError = ChangeSignInError.Failed(AccountError.NotSignedIn) }
        val sut = opened(service)

        sut.sendCommand(SignInMethodsCommand.AddGoogle)

        assertEquals(SignInMethodsStep.Unreadable, sut.state.step)
        assertEquals(SignInMethodsError.AccountGone, sut.state.error)
    }

    @Test
    fun `a removal that cannot be read again offers to read once more`() = runTest {
        val service = service(Method.Google, Method.Password).apply { isRemovalAnsweredWithOldList = true }
        val sut = opened(service)
        sut.sendCommand(SignInMethodsCommand.AskRemoval(AccountProvider.Password))
        service.methodsError = AccountError.Offline

        sut.sendCommand(SignInMethodsCommand.Remove)

        assertEquals(SignInMethodsStep.Unreadable, sut.state.step)
        assertEquals(SignInMethodsError.Change(ChangeSignInError.Failed(AccountError.Offline)), sut.state.error)
    }

    @Test
    fun `back leaves a step without a call`() = runTest {
        val service = service()
        val sut = opened(service, SignInMethodsEntry.AddPassword)

        sut.sendCommand(SignInMethodsCommand.BackToList)

        assertEquals(SignInMethodsStep.List, sut.state.step)
        assertEquals(listOf("methods"), service.calls)
    }

    @Test
    fun `the code of the browser is shown while it waits`() = runTest {
        val service = service()
        val sut = opened(service)

        service.browserSignIn.value = BrowserSignIn("47 82")
        assertEquals("47 82", sut.state.browserCode)

        service.browserSignIn.value = null
        assertNull(sut.state.browserCode)
    }
}
