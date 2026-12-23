package de.felixlf.gradingscale2.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class NavEntryProviderTest {
    /** The provider throws for a route without a screen. Equal keys would share one ViewModel and one saved state. */
    @Test
    fun everyTabAndRoute_hasAScreenWithItsOwnKey() {
        val provider = navEntryProvider(AppNavControllerImpl(AppNavState.Start))
        val keys = Destinations.entries + allRoutes
        assertEquals(keys.size, keys.map { provider(it).contentKey }.toSet().size)
    }
}
