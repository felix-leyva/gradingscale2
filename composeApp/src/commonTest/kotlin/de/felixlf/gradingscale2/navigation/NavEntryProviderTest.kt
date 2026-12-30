package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

class NavEntryProviderTest {
    /**
     * The provider throws for a route without a screen. Equal keys would share one ViewModel and one saved state. The
     * texts are compared too: the key of an entry is made from them, and only this version of the library adds the type.
     */
    @Test
    fun everyTabPartAndRoute_hasAScreenWithItsOwnKey() {
        val controller = AppNavControllerImpl(AppNavState.Start)
        val copies = ImportedCopies(controller, SnackbarHostState(), CoroutineScope(EmptyCoroutineContext))
        val provider = navEntryProvider(controller, copies, onOpenSettings = {})
        val keys = Destinations.entries + RubricPart.entries + allRoutes
        assertEquals(keys.size, keys.map { provider(it).contentKey }.toSet().size)
        assertEquals(keys.size, keys.map { it.toString() }.toSet().size)
    }
}
