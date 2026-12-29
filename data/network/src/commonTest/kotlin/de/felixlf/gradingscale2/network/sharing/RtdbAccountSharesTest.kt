package de.felixlf.gradingscale2.network.sharing

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlin.test.Test
import kotlin.test.assertEquals

/** What an account's shares are asked with: the token of that account, or nothing at all. */
class RtdbAccountSharesTest {
    private val server = FakeSharedServer()
    private val id = ShareId.random()

    private fun shares(accounts: SharingTestAccounts) = rtdbAccountShares(server.client, server.databaseUrl, accounts)

    private suspend fun assertSignInNeeded(accounts: SharingTestAccounts) {
        val sut = shares(accounts)

        assertEquals(SharingError.SignInNeeded.left(), sut.list(TEACHER))
        assertEquals(SharingError.SignInNeeded.left(), sut.stop(TEACHER, id))
        assertEquals(SharingError.SignInNeeded.left(), sut.retireSharer(TEACHER))
    }

    private fun tokensSent() = server.requests.map { TokenClaims.parse(it.url.parameters["auth"].orEmpty()) }

    @Test
    fun signedOutOrExpiredSendsNothing_alsoNotAsTheAnonymousSession() = sharedContract({ server }) {
        assertSignInNeeded(SharingTestAccounts.signedOut())
        assertSignInNeeded(SharingTestAccounts.expired())

        assertEquals(emptyList(), this@RtdbAccountSharesTest.server.requests)
    }

    @Test
    fun anotherAccountSendsNothing() = sharedContract({ server }) {
        assertSignInNeeded(SharingTestAccounts.signedIn("other"))

        assertEquals(emptyList(), this@RtdbAccountSharesTest.server.requests)
    }

    /** The session still names the teacher, but the token is of the account that signed in meanwhile. */
    @Test
    fun aTokenOfAnotherAccountIsNotSent() = sharedContract({ server }) {
        val session = SharingTestAccounts.session(TEACHER, isConfirmed = true)
        assertSignInNeeded(SharingTestAccounts(session) { SharingTestAccounts.token("other") })

        assertEquals(emptyList(), this@RtdbAccountSharesTest.server.requests)
    }

    @Test
    fun aRenewedTokenOfAnotherAccountIsNotSent() = sharedContract({ server }) {
        val stale = SharingTestAccounts.token(TEACHER, emailVerified = false)
        this@RtdbAccountSharesTest.server.refusedTokens += checkNotNull(stale.getOrNull()).value
        val session = SharingTestAccounts.session(TEACHER, isConfirmed = true)
        val accounts = SharingTestAccounts(session) { forced -> if (forced) SharingTestAccounts.token("other") else stale }

        assertSignInNeeded(accounts)

        val sent = this@RtdbAccountSharesTest.tokensSent()
        // The refused one, once for each of the three operations.
        assertEquals(listOf<String?>(TEACHER, TEACHER, TEACHER), sent.map { it?.uid })
    }

    @Test
    fun aRefusedTokenIsRenewedForTheSameAccount() = sharedContract({ server }) {
        val stale = SharingTestAccounts.token(TEACHER, emailVerified = false)
        this@RtdbAccountSharesTest.server.refusedTokens += checkNotNull(stale.getOrNull()).value
        val session = SharingTestAccounts.session(TEACHER, isConfirmed = true)
        val accounts = SharingTestAccounts(session) { forced -> if (forced) SharingTestAccounts.token(TEACHER) else stale }

        assertEquals(Unit.right(), this@RtdbAccountSharesTest.shares(accounts).list(TEACHER).map {})
        assertEquals(1, accounts.forcedRefreshes)
    }

    @Test
    fun aSessionThatCannotBeRenewedNeedsASignIn() = sharedContract({ server }) {
        val stale = SharingTestAccounts.token(TEACHER)
        this@RtdbAccountSharesTest.server.refusedTokens += checkNotNull(stale.getOrNull()).value
        val session = SharingTestAccounts.session(TEACHER, isConfirmed = true)
        assertSignInNeeded(SharingTestAccounts(session) { forced -> if (forced) AccountError.SessionExpired.left() else stale })
    }
}
