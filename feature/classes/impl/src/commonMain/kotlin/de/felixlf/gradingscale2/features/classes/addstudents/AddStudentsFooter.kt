package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Pinned below the body: divider, the inline error after a failed add (OQ-6 A, a polite live region; a snackbar would
 * sit under the scrim), then phone one full-width 48 dp "Add 3 students" pill, desktop Cancel + a 40 dp Add button.
 * At 0 the button reads "Add students" and is disabled; while adding it is disabled too, so a double tap adds once.
 */
@Composable
internal fun AddStudentsFooter(
    state: AddStudentsState,
    isDesktop: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(
                start = if (isDesktop) 24.dp else 16.dp,
                end = if (isDesktop) 24.dp else 16.dp,
                top = if (isDesktop) 16.dp else 12.dp,
                bottom = if (isDesktop) 20.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.hasFailed) {
                Text(
                    text = stringResource(Res.string.classes_add_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val label = addButtonLabel(state.addCount)
            if (isDesktop) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(stringResource(Res.string.rubric_editor_delete_cancel))
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = state.canAdd,
                        modifier = Modifier.heightIn(min = 40.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                    ) { Text(text = label) }
                }
            } else {
                Button(
                    onClick = onConfirm,
                    enabled = state.canAdd,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(text = label, textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun AddStudentsFooterPreview(darkTheme: Boolean, isDesktop: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (isDesktop) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AddStudentsFooter(AddStudentsPreviewData.board54, isDesktop, onConfirm = {}, onCancel = {})
            AddStudentsFooter(AddStudentsPreviewData.failed, isDesktop, onConfirm = {}, onCancel = {})
            AddStudentsFooter(AddStudentsPreviewData.emptyPaste, isDesktop, onConfirm = {}, onCancel = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun AddStudentsFooterPhonePreview() = AddStudentsFooterPreview(darkTheme = false, isDesktop = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AddStudentsFooterPhoneHugeDarkPreview() = AddStudentsFooterPreview(darkTheme = true, isDesktop = false)

@Preview(widthDp = 860)
@Composable
private fun AddStudentsFooterDesktopPreview() = AddStudentsFooterPreview(darkTheme = false, isDesktop = true)
