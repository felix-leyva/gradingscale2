package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_leave_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_leave_discard
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_leave_keep_editing
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_leave_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_draft
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "Leave without saving?" body shared by the phone sheet (buttons stacked) and the desktop dialog
 * (Discard · spacer · Keep editing · Save as draft, wrapping on narrow windows). "Save as draft" is absent without a
 * scale (OQ-3). Scrolls itself so a large font never clips the buttons inside the sheet (spec §11).
 */
@Composable
internal fun LeaveWizardContent(
    titleName: String?,
    canSaveDraft: Boolean,
    isDesktop: Boolean,
    onSaveDraft: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = titleName ?: stringResource(Res.string.rubric_wizard_title)
    val padding = if (isDesktop) PaddingValues(24.dp) else PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_wizard_leave_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(Res.string.rubric_wizard_leave_body, name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isDesktop) {
            DialogButtons(canSaveDraft, onSaveDraft, onKeepEditing, onDiscard)
        } else {
            SheetButtons(canSaveDraft, onSaveDraft, onKeepEditing, onDiscard)
        }
    }
}

@Composable
private fun SheetButtons(canSaveDraft: Boolean, onSaveDraft: () -> Unit, onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canSaveDraft) {
            Button(onClick = onSaveDraft, modifier = buttonModifier) {
                Text(stringResource(Res.string.rubric_wizard_save_draft), textAlign = TextAlign.Center)
            }
        }
        OutlinedButton(
            onClick = onKeepEditing,
            modifier = buttonModifier,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(stringResource(Res.string.rubric_wizard_leave_keep_editing), textAlign = TextAlign.Center)
        }
        TextButton(onClick = onDiscard, modifier = buttonModifier) {
            Text(
                stringResource(Res.string.rubric_wizard_leave_discard),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DialogButtons(canSaveDraft: Boolean, onSaveDraft: () -> Unit, onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onDiscard, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(stringResource(Res.string.rubric_wizard_leave_discard), color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.weight(1f))
        if (canSaveDraft) {
            TextButton(onClick = onKeepEditing, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.rubric_wizard_leave_keep_editing))
            }
            Button(onClick = onSaveDraft, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.rubric_wizard_save_draft))
            }
        } else {
            Button(onClick = onKeepEditing, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.rubric_wizard_leave_keep_editing))
            }
        }
    }
}

@Composable
private fun LeaveWizardContentPreview(darkTheme: Boolean, isDesktop: Boolean, titleName: String?, canSaveDraft: Boolean = true) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            LeaveWizardContent(
                titleName = titleName,
                canSaveDraft = canSaveDraft,
                isDesktop = isDesktop,
                onSaveDraft = {},
                onKeepEditing = {},
                onDiscard = {},
            )
        }
    }

@Preview(widthDp = 390)
@Composable
private fun LeaveWizardContentPhoneLightPreview() =
    LeaveWizardContentPreview(darkTheme = false, isDesktop = false, titleName = WizardPreviewData.NAME)

@Preview(widthDp = 390)
@Composable
private fun LeaveWizardContentPhoneDarkPreview() = LeaveWizardContentPreview(darkTheme = true, isDesktop = false, titleName = null)

@Preview(widthDp = 440)
@Composable
private fun LeaveWizardContentDesktopLightPreview() =
    LeaveWizardContentPreview(darkTheme = false, isDesktop = true, titleName = WizardPreviewData.NAME)

@Preview(widthDp = 440)
@Composable
private fun LeaveWizardContentDesktopNoScaleDarkPreview() =
    LeaveWizardContentPreview(darkTheme = true, isDesktop = true, titleName = null, canSaveDraft = false)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun LeaveWizardContentLargeFontPreview() =
    LeaveWizardContentPreview(darkTheme = false, isDesktop = false, titleName = WizardPreviewData.NAME)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun LeaveWizardContentDesktopNarrowHugeFontPreview() =
    LeaveWizardContentPreview(darkTheme = false, isDesktop = true, titleName = WizardPreviewData.NAME)
