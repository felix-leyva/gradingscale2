package de.felixlf.gradingscale2.entities.features.account.status

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountStatusUIModelTest {
    private fun TestScope.model(service: FakeAccountService) = AccountStatusUIModelImpl(backgroundScope, service)

    private fun signedIn(email: String?) = AccountSession.SignedIn(testAccount(email = email), survivesRestart = true)

    @Test
    fun `AC-1 restoring is its own state and can end either way`() = runTest {
        listOf(
            signedIn("zoe@example.com") to AccountStatusUIState.SignedIn("Z"),
            AccountSession.SignedOut to AccountStatusUIState.SignedOut,
        ).forEach { (session, expected) ->
            val service = FakeAccountService(AccountSession.Restoring)

            model(service).uiState.test {
                assertEquals(AccountStatusUIState.Restoring, awaitItem())
                service.session.value = session
                assertEquals(expected, awaitItem())
            }
        }
    }

    @Test
    fun `AC-1 the current session is shown before anyone collects`() = runTest {
        val sut = model(FakeAccountService(signedIn("ana@example.com")))

        assertEquals(AccountStatusUIState.SignedIn("A"), sut.uiState.value)
    }

    @Test
    fun `AC-1 an account without an address has no initial`() = runTest {
        assertEquals(AccountStatusUIState.SignedIn(null), model(FakeAccountService(signedIn(null))).uiState.value)
        assertEquals(AccountStatusUIState.SignedIn(null), model(FakeAccountService(signedIn(""))).uiState.value)
    }

    @Test
    fun `AC-4 an expired session is reported with and without an account`() = runTest {
        val known = FakeAccountService(AccountSession.SignInExpired(testAccount(email = "maria@example.com")))
        val unreadable = FakeAccountService(AccountSession.SignInExpired(null))

        assertEquals(AccountStatusUIState.Expired("M"), model(known).uiState.value)
        assertEquals(AccountStatusUIState.Expired(null), model(unreadable).uiState.value)
    }
}
