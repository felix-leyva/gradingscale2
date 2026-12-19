package de.felixlf.gradingscale2.features.rubric.list

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIModel

internal class RubricListViewModel(
    uiModel: RubricListUIModel,
) : ViewModel(uiModel.scope),
    RubricListUIModel by uiModel
