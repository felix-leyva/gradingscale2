package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_continue
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_continue_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_name_and_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_start
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_start_cd
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationGroup
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

private val ButtonPadding = PaddingValues(horizontal = 16.dp)

/**
 * "Continue" (filled) or "Start" (outlined) of one row; nothing without a next student. The list repeats these words, so
 * a screen reader also hears which evaluation it is and who is next.
 */
@Composable
internal fun EvaluationGradingButton(item: EvaluationListItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val nextStudent = item.nextStudent ?: return
    val spokenText = stringResource(
        if (item.group == EvaluationGroup.InProgress) Res.string.rubric_evaluations_continue_cd else Res.string.rubric_evaluations_start_cd,
        spokenEvaluationName(item),
        nameOrMissing(nextStudent.name),
    )
    val buttonModifier = modifier.heightIn(min = 40.dp)
    val textModifier = Modifier.semantics { contentDescription = spokenText }
    if (item.group == EvaluationGroup.InProgress) {
        Button(onClick = onClick, modifier = buttonModifier, contentPadding = ButtonPadding) {
            Text(text = stringResource(Res.string.rubric_evaluations_continue), modifier = textModifier)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = buttonModifier,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            contentPadding = ButtonPadding,
        ) {
            Text(text = stringResource(Res.string.rubric_evaluations_start), modifier = textModifier)
        }
    }
}

@Composable
private fun spokenEvaluationName(item: EvaluationListItem): String {
    val name = nameOrMissing(item.name)
    return if (item.className.isBlank()) name else stringResource(Res.string.rubric_evaluations_name_and_class, name, item.className)
}

@Composable
private fun EvaluationGradingButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(modifier = Modifier.padding(16.dp)) {
            EvaluationPreviewData.listSections.forEach { EvaluationGradingButton(item = it.items.first(), onClick = {}) }
        }
    }
}

@Preview
@Composable
private fun EvaluationGradingButtonLightPreview() = EvaluationGradingButtonPreview(darkTheme = false)

@Preview
@Composable
private fun EvaluationGradingButtonDarkPreview() = EvaluationGradingButtonPreview(darkTheme = true)
