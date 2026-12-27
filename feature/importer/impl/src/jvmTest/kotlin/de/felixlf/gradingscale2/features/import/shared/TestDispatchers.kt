package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.Dispatchers

internal object TestDispatchers : DispatcherProvider {
    override val main = Dispatchers.Unconfined
    override val immediate = Dispatchers.Unconfined
    override val io = Dispatchers.Unconfined
}
