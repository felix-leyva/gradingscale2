package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.back_to_class_cd
import de.felixlf.gradingscale2.core.ui.resources.back_to_evaluation_cd
import de.felixlf.gradingscale2.core.ui.resources.back_to_named_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_back_cd
import de.felixlf.gradingscale2.uicomponents.adaptive.BackTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalBackTarget
import org.jetbrains.compose.resources.stringResource

/** The evaluation's arrow: its list, or the class it was opened from, which is always the class it belongs to. */
@Composable
internal fun evaluationBackDescription(className: String): String = when (LocalBackTarget.current) {
    BackTarget.Class -> if (className.isBlank()) {
        stringResource(Res.string.back_to_class_cd)
    } else {
        stringResource(Res.string.back_to_named_cd, className)
    }
    BackTarget.Classes -> stringResource(Res.string.classes_back_cd)
    BackTarget.Evaluations, null -> stringResource(Res.string.rubric_grading_back_cd)
}

/** The student's arrow: always the evaluation, by its name. */
@Composable
internal fun gradingBackDescription(evaluationName: String): String = if (evaluationName.isBlank()) {
    stringResource(Res.string.back_to_evaluation_cd)
} else {
    stringResource(Res.string.back_to_named_cd, evaluationName)
}
