package de.felixlf.gradingscale2.entities

import app.cash.molecule.RecompositionMode
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import kotlinx.coroutines.CoroutineScope

internal class TestStateProducer(
    override val scope: CoroutineScope,
) : StateProducer {
    override val recompositionMode: RecompositionMode = RecompositionMode.Immediate
}
