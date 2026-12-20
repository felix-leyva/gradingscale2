package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_confirm
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless body shared by the phone sheet (screen 45: "Cancel" first and filled, then "Delete and recalculate"
 * outlined in error colours, both full width) and the desktop dialog (screen 49: destructive text button at the
 * start, "Cancel" filled at the end).
 */
@Composable
internal fun DeleteCriterionContent(
    title: String,
    body: String,
    layout: CriteriaTreeLayout,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val padding = if (isDesktop) PaddingValues(24.dp) else PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    Column(modifier = modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isDesktop) DialogButtons(onCancel, onConfirm) else SheetButtons(onCancel, onConfirm)
    }
}

@Composable
private fun SheetButtons(onCancel: () -> Unit, onConfirm: () -> Unit) {
    val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onCancel, modifier = buttonModifier) {
            Text(stringResource(Res.string.rubric_editor_delete_cancel), textAlign = TextAlign.Center)
        }
        OutlinedButton(
            onClick = onConfirm,
            modifier = buttonModifier,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(stringResource(Res.string.rubric_editor_delete_confirm), textAlign = TextAlign.Center)
        }
    }
}

/** FlowRow: at narrow widths or large font scales "Cancel" wraps under the destructive button instead of being squeezed. */
@Composable
private fun DialogButtons(onCancel: () -> Unit, onConfirm: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(stringResource(Res.string.rubric_editor_delete_confirm), color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = onCancel, modifier = Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 24.dp)) {
            Text(stringResource(Res.string.rubric_editor_delete_cancel))
        }
    }
}

@Composable
private fun DeleteCriterionContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    isMain: Boolean,
) = AppTheme(darkTheme = darkTheme) {
    val target = if (isMain) EditRubricPreviewData.grammarTarget else EditRubricPreviewData.accentsTarget
    val impact = if (isMain) EditRubricPreviewData.grammarImpact else EditRubricPreviewData.accentsImpact
    val colorScheme = MaterialTheme.colorScheme
    val color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
    Surface(color = color) {
        DeleteCriterionContent(
            title = deleteCriterionTitle(target),
            body = deleteCriterionBody(target, impact),
            layout = layout,
            onCancel = {},
            onConfirm = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeleteCriterionContentPhoneMainLightPreview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = true)

@Preview(widthDp = 390)
@Composable
private fun DeleteCriterionContentPhoneLeafDarkPreview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, isMain = false)

@Preview(widthDp = 440)
@Composable
private fun DeleteCriterionContentDesktopMainLightPreview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, isMain = true)

@Preview(widthDp = 440)
@Composable
private fun DeleteCriterionContentDesktopLeafDarkPreview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, isMain = false)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun DeleteCriterionContentPhoneFontScale13Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeleteCriterionContentPhoneFontScale2Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = false)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun DeleteCriterionContentDesktopFontScale13Preview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, isMain = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeleteCriterionContentDesktopFontScale2Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, isMain = false)
