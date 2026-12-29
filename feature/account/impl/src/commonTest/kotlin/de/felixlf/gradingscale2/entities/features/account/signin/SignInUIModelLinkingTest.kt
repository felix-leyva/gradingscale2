package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.googleMethod
import de.felixlf.gradingscale2.entities.features.account.common.passwordMethod
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** #104: the address has an account already, and the other way to sign in ends up in that one. */
class SignInUIModelLinkingTest {
    private val address = "teacher@example.com"
    private val either = SignInStep.AlreadyHasAccount(ExistingWay.GoogleOrPassword, address)
    private val password = SignInStep.AlreadyHasAccount(ExistingWay.Password, address)
    private val google = testAccount(provider = AccountProvider.Google).copy(email = "Teacher@Example.com")

    private fun service(canSignInWithGoogle: Boolean = true, canAddGoogle: Boolean = canSignInWithGoogle) =
        FakeAccountService(canSignInWithGoogle = canSignInWithGoogle, canAddGoogle = canAddGoogle).apply {
            createResult = AccountError.EmailInUse.left()
            googleResult = google.right()
            methods = persistentListOf(googleMethod)
        }

    private fun TestScope.taken(service: FakeAccountService) = modelAt(SignInStep.CreateAccount, service).apply {
        sendCommand(SignInCommand.SubmitCreateAccount("password1"))
    }

    private fun TestScope.refusedGoogle(service: FakeAccountService, told: String? = address) = signInModel(service).apply {
        service.googleResult = ProviderSignInError.EmailHasOtherSignIn(told).left()
        sendCommand(SignInCommand.ContinueWithGoogle)
    }

    private fun SignInUIModel.sent(): List<SignInUIEvent> = generateSequence { events.tryReceive().getOrNull() }.toList()

    @Test
    fun `a taken address leads to the existing account, without an error`() = runTest {
        val sut = taken(service())

        assertEquals(either, sut.uiState.value.step)
        assertNull(sut.uiState.value.error)
        assertEquals(address, sut.uiState.value.email)
    }

    @Test
    fun `without Google a taken address stays on the form with its error`() = runTest {
        val sut = taken(service(canSignInWithGoogle = false))

        assertEquals(SignInStep.CreateAccount, sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.EmailInUse), sut.uiState.value.error)
    }

    @Test
    fun `Google for that account leads on to adding the password`() = runTest {
        val sut = taken(service())

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.ShowSignInMethods(SignInMethodsEntry.AddPassword)), sut.sent())
    }

    @Test
    fun `an account with a password already has nothing to add`() = runTest {
        val service = service().apply { methods = persistentListOf(googleMethod, passwordMethod) }
        val sut = taken(service)

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.Finished), sut.sent())
    }

    @Test
    fun `an unreadable list adds nothing and still ends signed in`() = runTest {
        val sut = taken(service().apply { methodsError = AccountError.Offline })

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.Finished), sut.sent())
    }

    @Test
    fun `another Google account is named and nothing is added to it`() = runTest {
        val service = service().apply { googleResult = google.copy(email = "other@example.com").right() }
        val sut = taken(service)

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(SignInStep.SignedIn, sut.uiState.value.step)
        assertEquals("other@example.com", sut.uiState.value.email)
        assertEquals(SignInNotice.OtherAccount(address), sut.uiState.value.notice)
        assertEquals(emptyList(), sut.sent())
        assertEquals(listOf("create $address", "google"), service.calls)
    }

    @Test
    fun `the password of that account signs in and adds nothing`() = runTest {
        val service = service()
        val sut = taken(service)

        sut.sendCommand(SignInCommand.ShowSignIn)
        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.Finished), sut.sent())
    }

    @Test
    fun `refused Google leads to the password, then on to adding Google`() = runTest {
        val service = service()
        val sut = refusedGoogle(service)
        assertEquals(password, sut.uiState.value.step)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.ShowSignInMethods(SignInMethodsEntry.AddGoogle)), sut.sent())
    }

    @Test
    fun `where Google cannot be added the password just signs in`() = runTest {
        val sut = refusedGoogle(service(canAddGoogle = false))

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.Finished), sut.sent())
    }

    @Test
    fun `an unconfirmed password account is sent to its inbox first`() = runTest {
        val service = service().apply { signInResult = testAccount(isEmailConfirmed = false).right() }
        val sut = refusedGoogle(service)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Sent), sut.uiState.value.step)
        assertEquals(emptyList(), sut.sent())
    }

    @Test
    fun `a refusal without an address asks for it`() = runTest {
        val sut = refusedGoogle(service(), told = null)

        assertEquals(SignInStep.AlreadyHasAccount(ExistingWay.Password, ""), sut.uiState.value.step)
        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        assertEquals(SignInError.MissingEmail, sut.uiState.value.error)
    }

    @Test
    fun `a half-deleted account leads to its deletion, not to adding a way`() = runTest {
        val service = service()
        val deletion = DeletionFakes(service).apply { unfinished = unfinishedAccount(removesLocalData = false, canCancel = false) }
        val sut = signInModel(service, deletion)
        sut.sendCommand(SignInCommand.ShowCreateAccount)
        sut.sendCommand(SignInCommand.SetEmail(address))
        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.DeleteAccount), sut.sent())
    }

    @Test
    fun `cancel leads back to the ways to sign in`() = runTest {
        val sut = taken(service())

        sut.sendCommand(SignInCommand.ShowProviders)

        assertEquals(SignInStep.Providers, sut.uiState.value.step)
    }

    @Test
    fun `the ways to sign in are offered only when signed in`() = runTest {
        val sut = signInModel(service())

        sut.sendCommand(SignInCommand.ShowSignInMethods)

        assertEquals(emptyList(), sut.sent())
    }
}
