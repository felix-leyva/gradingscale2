package de.felixlf.gradingscale2.features.gradeexport

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIModel

internal class ClassExportViewModel(uiModel: ClassExportUIModel) :
    ViewModel(uiModel.scope),
    ClassExportUIModel by uiModel
