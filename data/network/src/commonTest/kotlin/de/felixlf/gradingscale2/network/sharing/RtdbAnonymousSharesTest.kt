package de.felixlf.gradingscale2.network.sharing

import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertEquals

/** Who a hand-over acts as: the anonymous session, and nobody else. */
class RtdbAnonymousSharesTest {
    private val server = FakeSharedServer()
    private val accounts = SharingTestAccounts.signedIn(TEACHER)

    private fun shares(anonymous: SharingTestTokens) = rtdbAnonymousShares(server.client, server.databaseUrl, accounts, anonymous)

    private fun uidsSent() = server.requests.map { TokenClaims.parse(it.url.parameters["auth"].orEmpty())?.uid }.distinct()

    @Test
    fun everyRequestCarriesTheAnonymousToken() = sharedContract({ server }) {
        allowPublish(VISITOR)
        visitor.published(SharedContractSession.share())
        this@RtdbAnonymousSharesTest.server.requests.clear()

        assertEquals(HandOverResult.Done.right(), this@RtdbAnonymousSharesTest.shares(SharingTestTokens(VISITOR)).handOver(TEACHER))

        assertEquals(listOf<String?>(VISITOR), this@RtdbAnonymousSharesTest.uidsSent())
    }

    @Test
    fun aSessionWhichIsNotAnonymousReadsNoListAndChangesNothing() = sharedContract({ server }) {
        allowPublish(VISITOR)
        visitor.published(SharedContractSession.share())
        this@RtdbAnonymousSharesTest.server.requests.clear()
        val sut = this@RtdbAnonymousSharesTest.shares(SharingTestTokens(VISITOR, provider = "password"))

        assertEquals(HandOverResult.Nothing.right(), sut.handOver(TEACHER))

        val requests = this@RtdbAnonymousSharesTest.server.requests
        assertEquals(emptyList(), requests.filter { it.method == HttpMethod.Patch || "byOwner" in it.url.encodedPath })
    }

    @Test
    fun theSameUidAsTheTargetReadsNoListAndChangesNothing() = sharedContract({ server }) {
        val sut = this@RtdbAnonymousSharesTest.shares(SharingTestTokens(TEACHER))

        assertEquals(HandOverResult.Nothing.right(), sut.handOver(TEACHER))

        val requests = this@RtdbAnonymousSharesTest.server.requests
        assertEquals(emptyList(), requests.filter { it.method == HttpMethod.Patch || "byOwner" in it.url.encodedPath })
    }
}
