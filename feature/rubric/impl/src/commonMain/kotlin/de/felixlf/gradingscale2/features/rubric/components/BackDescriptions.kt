package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.back_to_evaluation_cd
import de.felixlf.gradingscale2.core.ui.resources.back_to_named_cd
import org.jetbrains.compose.resources.stringResource

/** The student's arrow: always the evaluation, by its name. */
@Composable
internal fun gradingBackDescription(evaluationName: String): String = if (evaluationName.isBlank()) {
    stringResource(Res.string.back_to_evaluation_cd)
} else {
    stringResource(Res.string.back_to_named_cd, evaluationName)
}
