package de.felixlf.gradingscale2.account

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestAccountsOnlyTest {
    private val list = "other@example.org, Test@Example.org ,uidOfListed"

    private fun signedIn(uid: String = "uid", email: String? = "test@example.org") =
        AccountSession.SignedIn(account(uid, email), survivesRestart = true)

    private fun account(uid: String, email: String?) = Account(uid, email, AccountProvider.Password, isEmailConfirmed = true)

    /** The calls on the account that is signed in, with [uid] as the one the screen shows. */
    private suspend fun AccountService.changeAll(uid: String): List<Either<Any, Any>> = listOf(
        confirmSignIn(SignInProof.Google),
        deleteAccount(uid),
        addPassword(uid, "secret"),
        addGoogle(uid),
        removeSignInMethod(uid, AccountProvider.Password),
    )

    private fun failures(error: AccountError) = listOf(
        ConfirmSignInError.Failed(error),
        DeleteAccountError.Refused(error),
        ChangeSignInError.Failed(error),
        ChangeSignInError.Failed(error),
        ChangeSignInError.Failed(error),
    )

    private suspend fun assertAllRefused(error: AccountError, session: AccountSession, testAccounts: String = list) {
        val service = RecordingAccountService(session)
        val answers = service.onlyTestAccounts(isDevelopment = true, testAccounts).changeAll("uid")

        assertEquals(failures(error), answers.map { it.leftOrNull() }, "$session, list: $testAccounts")
        assertEquals(emptyList(), service.calls)
    }

    private suspend fun assertAllPassedOn(session: AccountSession.SignedIn) {
        val service = RecordingAccountService(session)
        val uid = session.account.uid
        val answers = service.onlyTestAccounts(isDevelopment = true, list).changeAll(uid)

        assertTrue(answers.all { it.isRight() }, "$session")
        assertEquals(
            listOf("confirmSignIn", "deleteAccount $uid", "addPassword $uid", "addGoogle $uid", "removeSignInMethod $uid"),
            service.calls,
        )
    }

    @Test
    fun `an account on the list may be changed`() = runTest {
        assertAllPassedOn(signedIn(email = "test@example.org"))
        assertAllPassedOn(signedIn(email = "TEST@example.ORG "))
        assertAllPassedOn(signedIn(uid = "uidOfListed", email = "somebody@example.org"))
        assertAllPassedOn(signedIn(uid = "uidOfListed", email = null))
    }

    @Test
    fun `an account that is not on the list is not touched`() = runTest {
        listOf("somebody@example.org", "mytest@example.org", "test@example.org.example.com", "test@example.or", "", null).forEach {
            assertAllRefused(AccountError.NotATestAccount, signedIn(email = it))
        }
    }

    @Test
    fun `a uid is only the same with the same capitals`() = runTest {
        assertAllRefused(AccountError.NotATestAccount, signedIn(email = null), testAccounts = "UID")
    }

    @Test
    fun `an empty list refuses everything`() = runTest {
        listOf("", " ", " , ,").forEach { empty ->
            assertAllRefused(AccountError.NotATestAccount, signedIn(), empty)
            assertAllRefused(AccountError.NotATestAccount, signedIn(email = ""), empty)
            assertAllRefused(AccountError.NotATestAccount, signedIn(email = null), empty)
        }
    }

    @Test
    fun `without a signed-in account nothing is passed on`() = runTest {
        assertAllRefused(AccountError.NotSignedIn, AccountSession.SignedOut)
        assertAllRefused(AccountError.NotSignedIn, AccountSession.Restoring)
        assertAllRefused(AccountError.SessionExpired, AccountSession.SignInExpired(null))
        assertAllRefused(AccountError.SessionExpired, AccountSession.SignInExpired(account("uid", "test@example.org")))
    }

    @Test
    fun `another account than the one on the screen is not touched even if it is listed`() = runTest {
        listOf("test@example.org", "somebody@example.org").forEach { email ->
            val service = RecordingAccountService(signedIn(uid = "another", email = email))
            val answers = service.onlyTestAccounts(isDevelopment = true, list).changeAll("uid").drop(1)

            assertEquals(failures(AccountError.NotSignedIn).drop(1), answers.map { it.leftOrNull() })
            assertTrue(service.calls.none { "uid" in it })
        }
    }

    @Test
    fun `the account of the moment counts, not the one at the start`() = runTest {
        val service = RecordingAccountService(signedIn())
        val guarded = service.onlyTestAccounts(isDevelopment = true, list)
        service.session.value = signedIn(email = "somebody@example.org")

        assertEquals(failures(AccountError.NotATestAccount), guarded.changeAll("uid").map { it.leftOrNull() })
        assertEquals(emptyList(), service.calls)
    }

    @Test
    fun `an account is made and a reset mail sent only for an address on the list`() = runTest {
        val service = RecordingAccountService(signedIn())
        val guarded = service.onlyTestAccounts(isDevelopment = true, list)

        listOf("somebody@example.org", "mytest@example.org", "test@example.org,other@example.org", "").forEach {
            assertEquals(AccountError.NotATestAccount, guarded.createAccount(it, "secret").leftOrNull())
            assertEquals(AccountError.NotATestAccount, guarded.sendPasswordReset(it).leftOrNull())
        }
        assertEquals(emptyList(), service.calls)

        assertTrue(guarded.createAccount(" TEST@example.org", "secret").isRight())
        assertTrue(guarded.sendPasswordReset(" TEST@example.org").isRight())
        assertEquals(listOf("createAccount  TEST@example.org", "sendPasswordReset  TEST@example.org"), service.calls)
    }

    @Test
    fun `everything that changes no sign-in goes on for anybody`() = runTest {
        val service = RecordingAccountService(signedIn(email = "somebody@example.org"))
        val guarded = service.onlyTestAccounts(isDevelopment = true, "")

        guarded.signIn("somebody@example.org", "secret")
        guarded.sendConfirmationEmail()
        guarded.reload()
        guarded.idToken()
        guarded.signOut()

        assertEquals(listOf("signIn somebody@example.org", "sendConfirmationEmail", "reload", "idToken", "signOut"), service.calls)
        assertSame(service.session, guarded.session)
        assertTrue(guarded.canSignInWithGoogle)
    }

    @Test
    fun `production gets the service itself`() {
        val service = RecordingAccountService(signedIn())

        assertSame<AccountService>(service, service.onlyTestAccounts(isDevelopment = false, testAccounts = ""))
    }
}
