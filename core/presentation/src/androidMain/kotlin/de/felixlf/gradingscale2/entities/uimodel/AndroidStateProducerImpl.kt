package de.felixlf.gradingscale2.entities.uimodel

import app.cash.molecule.AndroidUiDispatcher
import app.cash.molecule.RecompositionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** The [StateProducer] of Android: [AndroidUiDispatcher] brings the display's frame clock, so Molecule recomposes once per frame. */
class AndroidStateProducerImpl : StateProducer {
    override val scope: CoroutineScope = CoroutineScope(AndroidUiDispatcher.Main + SupervisorJob())
    override val recompositionMode: RecompositionMode = RecompositionMode.ContextClock
}
