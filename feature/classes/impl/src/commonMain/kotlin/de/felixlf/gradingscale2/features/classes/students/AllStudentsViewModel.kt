package de.felixlf.gradingscale2.features.classes.students

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIModel

internal class AllStudentsViewModel(
    uiModel: AllStudentsUIModel,
) : ViewModel(uiModel.scope),
    AllStudentsUIModel by uiModel
