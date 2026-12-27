package de.felixlf.gradingscale2.network.di

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.network.sync.RtdbAccountDeletionServer
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AccountDeletionProvidersTest {
    private val on = AccountFeatures(isEnabled = true)
    private val off = AccountFeatures(isEnabled = false)
    private val url = "https://shared.invalid/"
    private var askedTokens = 0
    private val accounts = object : AccountService by FakeAccountService.signedIn("teacher") {
        override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> {
            askedTokens++
            return Either.Left(AccountError.NotSignedIn)
        }
    }

    @Test
    fun withoutAnAddressOrWithTheReleaseSwitchOff_nothingIsSentAndNothingSucceeds() = runTest {
        listOf(on to "", on to "  ", off to url, off to "").forEach { (features, address) ->
            val server = accountDeletionServerOf(features, address, accounts)

            assertFalse(server.isConfigured)
            assertTrue(server.isMarked("teacher").isLeft())
            assertTrue(server.mark("teacher").isLeft())
            assertTrue(server.deleteData("teacher").isLeft())
        }
        assertEquals(0, askedTokens)
    }

    @Test
    fun withAnAddressAndTheReleaseSwitchOn_theServerIsTheRealOne() {
        val server = assertIs<RtdbAccountDeletionServer>(accountDeletionServerOf(on, " $url ", accounts))

        assertTrue(server.isConfigured)
    }
}
