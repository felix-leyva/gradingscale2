package de.felixlf.gradingscale2.features.list.deletegradescaledialog

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleCommand
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIModel
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIState
import de.felixlf.gradingscale2.entities.uimodel.UIModel

internal class DeleteGradeScaleViewModel(
    uiModel: DeleteGradeScaleUIModel,
) : ViewModel(uiModel.scope), UIModel<DeleteGradeScaleUIState, DeleteGradeScaleCommand> by uiModel
