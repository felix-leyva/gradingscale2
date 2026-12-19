package de.felixlf.gradingscale2.entities.features.rubric.list

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/** Read-only list (OQ-2): taps are navigation, which the route owns, so there are no commands. */
internal interface RubricListUIModel : UIModel<RubricListUIState, Nothing>
