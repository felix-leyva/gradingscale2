package de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog

internal sealed interface DeleteGradeScaleCommand {
    data class Load(val gradeScaleId: String) : DeleteGradeScaleCommand
}
