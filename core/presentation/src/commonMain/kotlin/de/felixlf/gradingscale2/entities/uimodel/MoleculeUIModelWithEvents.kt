package de.felixlf.gradingscale2.entities.uimodel

/**
 * Legacy [UIModelWithEvents] specialization for event-emitting screens still backed by Molecule's [StateProducer].
 */
interface MoleculeUIModelWithEvents<out UIState, in UICommand, UIEvent> :
    MoleculeUIModel<UIState, UICommand>,
    UIModelWithEvents<UIState, UICommand, UIEvent>
