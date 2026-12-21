package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Body of every evaluation form in an AdaptiveModal: title (22/28), [content], then one FlowRow of actions — an
 * optional destructive text button at the start, "Cancel" and the filled primary at the end. FlowRow, so at narrow
 * widths or large font scales the buttons wrap instead of being squeezed (#20 deviation 14). Paddings match the
 * delete confirmation of #20 (sheet 16/8/16/24, dialog 24). Scrolls itself so a large font never clips the actions
 * inside the sheet (spec §11); [content] must therefore not be a lazy list.
 */
@Composable
internal fun ModalFormLayout(
    title: String,
    layout: CriteriaTreeLayout,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    destructiveLabel: String? = null,
    onDestructive: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val padding = when (layout) {
        CriteriaTreeLayout.Desktop -> PaddingValues(24.dp)
        CriteriaTreeLayout.Phone -> PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        content()
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            destructiveLabel?.let { label ->
                TextButton(onClick = onDestructive, modifier = Modifier.heightIn(min = 40.dp)) {
                    Text(label, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.weight(1f))
            }
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.rubric_editor_delete_cancel))
            }
            Button(
                onClick = onPrimary,
                enabled = primaryEnabled,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = 24.dp),
            ) {
                Text(primaryLabel)
            }
        }
    }
}

@Composable
private fun ModalFormLayoutPreview(darkTheme: Boolean, layout: CriteriaTreeLayout, destructiveLabel: String?) =
    AppTheme(darkTheme = darkTheme) {
        val colorScheme = MaterialTheme.colorScheme
        Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
            ModalFormLayout(
                title = "Evaluation details",
                layout = layout,
                primaryLabel = "Save",
                onPrimary = {},
                onCancel = {},
                destructiveLabel = destructiveLabel,
            ) {
                Text("Form content", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

@Preview(widthDp = 320)
@Composable
private fun ModalFormLayoutPhoneLightPreview() = ModalFormLayoutPreview(false, CriteriaTreeLayout.Phone, destructiveLabel = null)

@Preview(widthDp = 440)
@Composable
private fun ModalFormLayoutDesktopDarkPreview() = ModalFormLayoutPreview(true, CriteriaTreeLayout.Desktop, "Delete evaluation")

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ModalFormLayoutLargeFontPreview() = ModalFormLayoutPreview(false, CriteriaTreeLayout.Phone, "Delete evaluation")
