package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInStartTest {
    @Test
    fun `AC-2 a restoring session is not decided yet`() {
        assertEquals(SignInStart.Wait, SignInStart.of(AccountSession.Restoring))
    }

    @Test
    fun `AC-2 signed out opens the providers`() {
        assertEquals(SignInStart.Show(SignInStep.Providers), SignInStart.of(AccountSession.SignedOut))
    }

    @Test
    fun `AC-2 an expired email account opens the email form with its address`() {
        val session = AccountSession.SignInExpired(testAccount(email = "a@b.example"))

        assertEquals(SignInStart.Show(SignInStep.EmailSignIn, "a@b.example"), SignInStart.of(session))
    }

    @Test
    fun `AC-2 an expired account of another provider or an unreadable one opens the providers`() {
        val sessions = listOf(testAccount(provider = AccountProvider.Google), testAccount(provider = AccountProvider.Apple), null)

        sessions.forEach { account ->
            assertEquals(SignInStart.Show(SignInStep.Providers), SignInStart.of(AccountSession.SignInExpired(account)))
        }
    }

    @Test
    fun `AC-2 an unconfirmed email account is asked to check the inbox without claiming a mail was sent`() {
        val session = AccountSession.SignedIn(testAccount(email = "a@b.example", isEmailConfirmed = false), survivesRestart = false)

        assertEquals(
            SignInStart.Show(SignInStep.CheckInbox(ConfirmationMail.Earlier), "a@b.example"),
            SignInStart.of(session),
        )
    }

    @Test
    fun `AC-2 a confirmed account or a social one has nothing to do`() {
        val accounts = listOf(testAccount(), testAccount(provider = AccountProvider.Apple, isEmailConfirmed = false))

        accounts.forEach { account ->
            assertEquals(SignInStart.NothingToDo, SignInStart.of(AccountSession.SignedIn(account, survivesRestart = true)))
        }
    }
}
