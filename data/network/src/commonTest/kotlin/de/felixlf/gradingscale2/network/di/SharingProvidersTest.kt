package de.felixlf.gradingscale2.network.di

import arrow.core.left
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.RtdbSharedCatalog
import de.felixlf.gradingscale2.network.sharing.SharingTestAccounts
import de.felixlf.gradingscale2.network.sharing.SharingTestTokens
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SharingProvidersTest {
    private val on = AccountFeatures(isEnabled = true)
    private val off = AccountFeatures(isEnabled = false)

    @Test
    fun sharingIsAvailableOnlyWithADatabaseUrl() {
        assertFalse(sharingAvailabilityOf(on, "").isAvailable)
        assertFalse(sharingAvailabilityOf(on, "  ").isAvailable)
        assertTrue(sharingAvailabilityOf(on, "https://example.invalid/").isAvailable)
    }

    @Test
    fun withoutAUrl_theCatalogIsSwitchedOff_andAsksForNoToken() = runTest {
        val anonymous = SharingTestTokens("visitor", hasToken = false)
        val catalog = sharedCatalogOf(on, "", SharingTestAccounts.signedOut(), anonymous)

        val result = catalog.search(SharedType.Rubrics, "DE")

        assertEquals(SharingError.Disabled.left(), result)
        assertEquals(0, anonymous.refreshes)
    }

    @Test
    fun withTheReleaseSwitchOff_aUrlOffersNoSharing_andAsksForNoToken() = runTest {
        val url = "https://shared.invalid/"
        val anonymous = SharingTestTokens("visitor", hasToken = false)

        assertFalse(sharingAvailabilityOf(off, url).isAvailable)
        val result = sharedCatalogOf(off, url, SharingTestAccounts.signedOut(), anonymous).search(SharedType.Rubrics, "DE")

        assertEquals(SharingError.Disabled.left(), result)
        assertEquals(0, anonymous.refreshes)
    }

    @Test
    fun withoutSharing_aReportOfAPersonIsNotSent_andAsksForNoToken() = runTest {
        listOf(off to "https://shared.invalid/", on to "  ").forEach { (features, url) ->
            val anonymous = SharingTestTokens("visitor", hasToken = false)
            val catalog = sharedCatalogOf(features, url, SharingTestAccounts.signedOut(), anonymous)

            val result = catalog.reportPerson(ShareId.random(), SharerCode.random(), ReportReason.Person)

            assertEquals(SharingError.Disabled.left(), result)
            assertEquals(0, anonymous.refreshes)
        }
    }

    @Test
    fun withAUrl_theCatalogIsTheServerOne() {
        val catalog = sharedCatalogOf(on, " https://shared.invalid/ ", SharingTestAccounts.signedOut(), SharingTestTokens("visitor"))

        assertIs<RtdbSharedCatalog>(catalog)
    }

    @Test
    fun withoutSharing_theSharesOfAnAccountAreNotConfigured_andNothingIsAsked() = runTest {
        listOf(off to "https://shared.invalid/", on to "  ").forEach { (features, url) ->
            val accounts = SharingTestAccounts.signedIn("teacher")
            val shares = accountSharesOf(features, url, accounts)

            assertFalse(shares.isConfigured)
            assertEquals(SharingError.Disabled.left(), shares.list("teacher"))
            assertEquals(SharingError.Disabled.left(), shares.stop("teacher", ShareId.random()))
            assertEquals(SharingError.Disabled.left(), shares.retireSharer("teacher"))
        }
    }

    @Test
    fun withAUrlAndTheSwitchOn_theSharesOfAnAccountAreOnTheServer() {
        assertTrue(accountSharesOf(on, " https://shared.invalid/ ", SharingTestAccounts.signedOut()).isConfigured)
    }

    @Test
    fun withoutSharing_theHandOverSendsNothing_andAsksForNoToken() = runTest {
        listOf(off to "https://shared.invalid/", on to "").forEach { (features, url) ->
            val anonymous = SharingTestTokens("visitor", hasToken = false)

            val result = anonymousSharesOf(features, url, SharingTestAccounts.signedOut(), anonymous).handOver("teacher")

            assertEquals(SharingError.Disabled.left(), result)
            assertEquals(0, anonymous.refreshes)
        }
    }
}
