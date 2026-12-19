package de.felixlf.gradingscale2.features.rubric.overview

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.overview.RubricOverviewUIModel

internal class RubricOverviewViewModel(
    uiModel: RubricOverviewUIModel,
) : ViewModel(uiModel.scope),
    RubricOverviewUIModel by uiModel
