package de.felixlf.gradingscale2.network.di

import arrow.core.left
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharingTestAccounts
import de.felixlf.gradingscale2.network.sharing.SharingTestTokens
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SharingProvidersTest {
    @Test
    fun sharingIsAvailableOnlyWithADatabaseUrl() {
        assertFalse(sharingAvailabilityOf("").isAvailable)
        assertFalse(sharingAvailabilityOf("  ").isAvailable)
        assertTrue(sharingAvailabilityOf("https://example.invalid/").isAvailable)
    }

    @Test
    fun withoutAUrl_theCatalogIsSwitchedOff_andAsksForNoToken() = runTest {
        val anonymous = SharingTestTokens("visitor", hasToken = false)
        val catalog = sharedCatalogOf("", SharingTestAccounts.signedOut(), anonymous)

        val result = catalog.search(SharedType.Rubrics, "DE")

        assertEquals(SharingError.Disabled.left(), result)
        assertEquals(0, anonymous.refreshes)
    }

    /** A host which cannot resolve: the answer proves that the real client was built and tried. */
    @Test
    fun withAUrl_theCatalogTalksToTheServer() = runTest {
        val catalog = sharedCatalogOf("https://shared.invalid/", SharingTestAccounts.signedOut(), SharingTestTokens("visitor"))

        val result = catalog.search(SharedType.Rubrics, "DE")

        assertNotEquals(SharingError.Disabled, result.leftOrNull())
        assertTrue(result.isLeft())
    }
}
