package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/**
 * Coordinates the isolated weight-editing draft session, 1.5 s numeric debounce timers,
 * and buffered channel-backed one-shot impulses so caller criteria mutate only when Apply succeeds.
 */
internal interface WeightsEditorUIModel :
    UIModelWithEvents<WeightsEditorUIState, WeightsEditorCommand, WeightsEditorUIEvent>
