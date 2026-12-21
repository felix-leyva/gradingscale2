package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_preview_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_preview_empty
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.features.classes.students.dashedOutline
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop "Type or paste" (board 62): the field and the preview side by side, top-aligned. The preview is lazy, starts
 * with "PREVIEW · 4 NAMES · …" and is only as tall as its rows, up to the space the dialog leaves; with no names a
 * dashed box says what will appear. The phone sheet puts the same parts into its one list (AddStudentsPhoneSheet).
 */
@Composable
internal fun PasteTabContent(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit, modifier: Modifier = Modifier) {
    val preview = state.paste
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
        PasteNamesField(
            initialText = preview.text,
            onTextChange = { onCommand(AddStudentsCommand.EditPaste(it)) },
            isDesktop = true,
            readOnly = state.isAdding,
            modifier = Modifier.weight(1f),
        )
        val previewLabel = stringResource(Res.string.classes_paste_preview_cd)
        LazyColumn(
            modifier = Modifier.weight(1f).semantics { contentDescription = previewLabel },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "summary", contentType = "summary") { PasteSummaryText(preview, isDesktop = true) }
            if (!preview.hasRows) {
                item(key = "empty", contentType = "empty") { PreviewPlaceholder() }
            }
            items(preview.rows, key = { "row-" + it.index }, contentType = { "paste-row" }) { row ->
                PastePreviewRow(
                    item = row,
                    className = state.className,
                    isDesktop = true,
                    onToggle = { onCommand(AddStudentsCommand.ToggleDifferentPerson(row.index, row.name)) },
                )
            }
        }
    }
}

@Composable
private fun PreviewPlaceholder() {
    Box(modifier = Modifier.fillMaxWidth().dashedOutline(MaterialTheme.colorScheme.outlineVariant).padding(16.dp)) {
        Text(
            text = stringResource(Res.string.classes_paste_preview_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PasteTabContentPreview(darkTheme: Boolean, state: AddStudentsState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        PasteTabContent(state = state, onCommand = {}, modifier = Modifier.padding(24.dp))
    }
}

@Preview(widthDp = 860, heightDp = 520)
@Composable
private fun PasteTabContentFilledPreview() = PasteTabContentPreview(darkTheme = false, state = AddStudentsPreviewData.board54)

@Preview(widthDp = 860, heightDp = 520)
@Composable
private fun PasteTabContentEmptyDarkPreview() = PasteTabContentPreview(darkTheme = true, state = AddStudentsPreviewData.emptyPaste)
