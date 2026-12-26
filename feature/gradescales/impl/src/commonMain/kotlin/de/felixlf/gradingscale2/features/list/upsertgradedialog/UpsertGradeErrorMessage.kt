package de.felixlf.gradingscale2.features.list.upsertgradedialog

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_error_duplicate_name
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_error_duplicate_percentage
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_error_invalid_name
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_error_invalid_percentage
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import org.jetbrains.compose.resources.StringResource

/** The sentence the grade dialog shows for this error. */
internal fun UpsertGradeUIState.Error.message(): StringResource = when (this) {
    UpsertGradeUIState.Error.INVALID_PERCENTAGE -> Res.string.edit_grade_error_invalid_percentage
    UpsertGradeUIState.Error.INVALID_NAME -> Res.string.edit_grade_error_invalid_name
    UpsertGradeUIState.Error.DUPLICATE_NAME -> Res.string.edit_grade_error_duplicate_name
    UpsertGradeUIState.Error.DUPLICATE_PERCENTAGE -> Res.string.edit_grade_error_duplicate_percentage
}
