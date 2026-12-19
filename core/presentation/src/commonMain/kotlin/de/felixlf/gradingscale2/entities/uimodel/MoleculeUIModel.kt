package de.felixlf.gradingscale2.entities.uimodel

import kotlinx.coroutines.CoroutineScope

/**
 * Legacy [UIModel] specialization for screens still backed by CashApp Molecule's [StateProducer].
 * Keeps [StateProducer] off [UIModel] so new pure-Kotlin models have zero Molecule coupling.
 */
interface MoleculeUIModel<out UIState, in UICommand> : UIModel<UIState, UICommand> {
    val stateProducer: StateProducer

    override val scope: CoroutineScope
        get() = stateProducer.scope
}
