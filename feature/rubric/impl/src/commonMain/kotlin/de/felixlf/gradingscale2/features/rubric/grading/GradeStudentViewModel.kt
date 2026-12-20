package de.felixlf.gradingscale2.features.rubric.grading

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIModel

internal class GradeStudentViewModel(
    uiModel: GradeStudentUIModel,
) : ViewModel(uiModel.scope),
    GradeStudentUIModel by uiModel
