package de.felixlf.gradingscale2.navigation

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.Dispatchers

/** Everything on the test's main dispatcher, so waitForIdle also waits for the UIModels. */
internal object MainDispatchers : DispatcherProvider {
    override val main = Dispatchers.Main
    override val immediate = Dispatchers.Main.immediate
    override val io = Dispatchers.Main
}
