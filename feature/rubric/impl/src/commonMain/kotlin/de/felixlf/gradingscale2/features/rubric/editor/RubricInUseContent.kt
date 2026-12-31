package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric_used_archived
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric_used_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric_used_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_close
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says how many evaluations keep the rubric and what to do first, in the look of ConfirmContent, whose place it takes. The
 * line about archived classes is always there: nobody here knows whether one of them is archived.
 */
@Composable
internal fun RubricInUseContent(
    name: String,
    evaluationCount: Int,
    layout: CriteriaTreeLayout,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val buttonModifier = if (isDesktop) Modifier.heightIn(min = 40.dp) else Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val padding = if (isDesktop) PaddingValues(24.dp) else PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_editor_delete_rubric_used_title, name),
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        BodyText(pluralStringResource(Res.plurals.rubric_editor_delete_rubric_used_body, evaluationCount, evaluationCount))
        BodyText(stringResource(Res.string.rubric_editor_delete_rubric_used_archived))
        Button(onClick = onClose, modifier = Modifier.align(Alignment.End).padding(top = 8.dp).then(buttonModifier)) {
            Text(stringResource(Res.string.rubric_share_close))
        }
    }
}

@Composable
private fun BodyText(text: String) =
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun RubricInUseContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    evaluationCount: Int,
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    val color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
    Surface(color = color) { RubricInUseContent(WizardPreviewData.NAME, evaluationCount, layout, onClose = {}) }
}

@Preview(widthDp = 390)
@Composable
private fun RubricInUseContentPhoneOneLightPreview() =
    RubricInUseContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, evaluationCount = 1)

@Preview(widthDp = 390)
@Composable
private fun RubricInUseContentPhoneManyDarkPreview() =
    RubricInUseContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, evaluationCount = 3)

@Preview(widthDp = 440)
@Composable
private fun RubricInUseContentDesktopManyLightPreview() =
    RubricInUseContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, evaluationCount = 3)

@Preview(widthDp = 440)
@Composable
private fun RubricInUseContentDesktopOneDarkPreview() =
    RubricInUseContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, evaluationCount = 1)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun RubricInUseContentHugeFontPreview() =
    RubricInUseContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, evaluationCount = 3)
