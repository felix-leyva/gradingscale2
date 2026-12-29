package de.felixlf.gradingscale2.features.list.exportdialog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_save_excel
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_btn_close
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_btn_copy_tsv
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_btn_copy_word
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val ButtonMinHeight = 48.dp

/**
 * The ways out for the grade table. The filled one is what is used most on that kind of device: copying on a phone, a file
 * on a desktop.
 */
@Composable
internal fun ExportDialogActionButtons(
    layout: AdaptiveLayout,
    enabled: Boolean,
    onCopyWord: () -> Unit,
    onCopyTsv: () -> Unit,
    onSaveFile: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledAction(Res.string.gradescale_export_btn_copy_word, enabled, onCopyWord, Modifier.fillMaxWidth())
            OutlinedAction(Res.string.export_save_excel, enabled, onSaveFile, Modifier.fillMaxWidth())
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextAction(Res.string.gradescale_export_btn_copy_tsv, onCopyTsv, enabled = enabled)
                TextAction(Res.string.gradescale_export_btn_close, onClose)
            }
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CloseAtStart(onClose)
            TextAction(Res.string.gradescale_export_btn_copy_tsv, onCopyTsv, enabled = enabled)
            OutlinedAction(Res.string.gradescale_export_btn_copy_word, enabled, onCopyWord)
            FilledAction(Res.string.export_save_excel, enabled, onSaveFile)
        }
    }
}

/** Away from the ways out, at the other end of the row. */
@Composable
private fun RowScope.CloseAtStart(onClose: () -> Unit) =
    Row(modifier = Modifier.weight(1f)) { TextAction(Res.string.gradescale_export_btn_close, onClose) }

@Composable
private fun FilledAction(text: StringResource, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = ButtonMinHeight)) {
        Text(text = stringResource(text), textAlign = TextAlign.Center)
    }
}

@Composable
private fun OutlinedAction(text: StringResource, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = ButtonMinHeight),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(text = stringResource(text), textAlign = TextAlign.Center)
    }
}

@Composable
private fun TextAction(text: StringResource, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = ButtonMinHeight)) { Text(stringResource(text)) }
}

@Composable
private fun ExportDialogActionButtonsPreview(darkTheme: Boolean, layout: AdaptiveLayout, enabled: Boolean) =
    AppTheme(darkTheme = darkTheme) {
        Surface { ExportDialogActionButtons(layout, enabled, onCopyWord = {}, onCopyTsv = {}, onSaveFile = {}, onClose = {}) }
    }

@Preview(widthDp = 360)
@Composable
private fun ExportDialogActionButtonsPhonePreview() =
    ExportDialogActionButtonsPreview(darkTheme = false, layout = AdaptiveLayout.Phone, enabled = true)

@Preview(widthDp = 712)
@Composable
private fun ExportDialogActionButtonsDesktopDisabledPreview() =
    ExportDialogActionButtonsPreview(darkTheme = true, layout = AdaptiveLayout.Desktop, enabled = false)
