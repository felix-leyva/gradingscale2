package de.felixlf.gradingscale2.features.rubric.editor

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel

internal class EditRubricViewModel(
    uiModel: EditRubricUIModel,
) : ViewModel(uiModel.scope),
    EditRubricUIModel by uiModel
