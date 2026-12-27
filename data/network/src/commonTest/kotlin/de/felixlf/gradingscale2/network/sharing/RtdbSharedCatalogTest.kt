package de.felixlf.gradingscale2.network.sharing

import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What only the fake can show: the requests themselves, tokens the server refuses and accounts in odd states. */
class RtdbSharedCatalogTest {
    private fun contract(test: suspend SharedContractSession.(FakeSharedServer) -> Unit) {
        val server = FakeSharedServer()
        sharedContract({ server }) { test(server) }
    }

    private fun HttpRequestData.timeouts() =
        getCapabilityOrNull(HttpTimeoutCapability)!!.let { it.requestTimeoutMillis to it.socketTimeoutMillis }

    @Test
    fun aSearchAsksForOneCountryAndALongerPublishGetsMoreTime() = contract { server ->
        teacher.published(share())
        visitor.search(SharedType.GradeScales, "DE")

        val search = server.requests.last()
        assertEquals("/shared/v1/index/gradeScales.json", search.url.encodedPath)
        assertEquals("\"country\"", search.url.parameters["orderBy"])
        assertEquals("\"DE\"", search.url.parameters["equalTo"])
        assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, search.timeouts())
        val publish = server.requests.single { it.method == HttpMethod.Patch }
        assertEquals("/shared/v1.json", publish.url.encodedPath)
        assertEquals<Pair<Long?, Long?>>(60_000L to 60_000L, publish.timeouts())
    }

    @Test
    fun aWrongCountryIsNotSent() = contract { server ->
        assertEquals(SharingError.Invalid(ShareProblem.Country).left(), visitor.search(SharedType.Rubrics, "de"))
        assertEquals(0, server.requests.size)
    }

    @Test
    fun aRefusedAccountTokenIsRenewedOnce() = contract { server ->
        val old = SharingTestAccounts.token(TEACHER)
        server.refusedTokens += old.getOrNull()!!.value
        // Another uid, so that the renewed token differs from the refused one.
        val renewing = SharingTestAccounts(SharingTestAccounts.session(TEACHER, isConfirmed = true)) { forced ->
            if (forced) SharingTestAccounts.token(COLLEAGUE) else old
        }

        device(renewing).published(share())

        assertEquals(1, renewing.forcedRefreshes)
    }

    @Test
    fun aRefusedAnonymousTokenIsRenewedOnce() = contract { server ->
        val tokens = SharingTestTokens(VISITOR)
        server.refusedTokens += tokens.getTokenFlow().value!!
        val renewing = object : AuthTokenProvider {
            override fun getTokenFlow() = tokens.getTokenFlow()

            override suspend fun refreshToken() = Result.success(SharingTestTokens(COLLEAGUE).getTokenFlow().value!!)
        }

        val share = share()
        device(SharingTestAccounts.signedOut(), renewing).published(share)

        // A renewed session with another uid: the whole request is built for that one.
        assertEquals("\"$COLLEAGUE\"", server.read("shared/v1/owners/${share.id.value}").toString())
    }

    @Test
    fun aTokenWhichStaysRefusedIsRejected() = contract { server ->
        val token = SharingTestAccounts.token(TEACHER)
        server.refusedTokens += token.getOrNull()!!.value
        val accounts = SharingTestAccounts(SharingTestAccounts.session(TEACHER, isConfirmed = true)) { token }

        assertEquals(SharingError.Rejected.left(), device(accounts).publish(share()))
        assertTrue(server.requests.none { it.method == HttpMethod.Patch })
    }

    @Test
    fun theLimitIsToldAlsoWithoutADateHeader() = contract { server ->
        server.sendsDate = false
        teacher.published(share())

        assertEquals(SharingError.TooSoon.left(), device(SharingTestAccounts.signedIn(TEACHER)).publish(share()))
    }

    @Test
    fun accountFailuresAreToldApart() = contract { server ->
        fun failing(error: AccountError) =
            device(SharingTestAccounts(SharingTestAccounts.session(TEACHER, isConfirmed = true)) { error.left() })

        assertEquals(SharingError.Unreachable.left(), failing(AccountError.Offline).publish(share()))
        assertEquals(SharingError.SignInNeeded.left(), failing(AccountError.SessionExpired).remove(ShareId.random()))
        assertEquals(0, server.requests.size)
    }

    @Test
    fun withoutAnAnonymousSessionNothingCanBeReadOrShared() = contract { server ->
        val none = device(SharingTestAccounts.signedOut(), SharingTestTokens(VISITOR, hasToken = false, canCreate = false))

        assertEquals(SharingError.Unreachable.left(), none.publish(share()))
        assertEquals(SharingError.Unreachable.left(), none.item(ShareId.random()))
        assertEquals(0, server.requests.size)
    }

    @Test
    fun aSessionWhichNeverFinishesRestoringIsNotWaitedForEver() = runTest {
        val catalog = RtdbSharedCatalog(
            FakeSharedServer().client,
            "https://example.test/",
            SharingTestAccounts(AccountSession.Restoring),
            SharingTestTokens(VISITOR),
        )

        assertEquals(SharingError.Unreachable.left(), catalog.publish(share()))
    }
}
