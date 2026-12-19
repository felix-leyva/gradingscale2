package de.felixlf.gradingscale2.entities.features.rubric.overview

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/** Read-only overview behind EditRubricRoute until #20 ships the editor (OQ-1). */
internal interface RubricOverviewUIModel : UIModel<RubricOverviewUIState, RubricOverviewCommand>
