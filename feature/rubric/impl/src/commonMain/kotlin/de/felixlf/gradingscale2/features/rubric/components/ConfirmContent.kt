package de.felixlf.gradingscale2.features.rubric.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Destructive confirmation in the #20 delete-criterion look: phone sheet = "Cancel" filled, then the destructive action
 * outlined in error colours, both full width; desktop dialog = destructive text button at the start, "Cancel" filled
 * at the end. Used for "Remove student" and "Delete evaluation" (OQ-6, OQ-9). [isConfirmEnabled] = false while the
 * confirmed action is running, so a second tap cannot start it twice. Scrolls itself: at 320 dp × 200 % a long title
 * and body outgrow the sheet (spec §11).
 */
@Composable
internal fun ConfirmContent(
    title: String,
    body: String,
    confirmLabel: String,
    layout: CriteriaTreeLayout,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    isConfirmEnabled: Boolean = true,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val padding = if (isDesktop) PaddingValues(24.dp) else PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isDesktop) {
            DialogButtons(confirmLabel, isConfirmEnabled, onConfirm, onCancel)
        } else {
            SheetButtons(confirmLabel, isConfirmEnabled, onConfirm, onCancel)
        }
    }
}

@Composable
private fun SheetButtons(confirmLabel: String, isConfirmEnabled: Boolean, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onCancel, modifier = buttonModifier) {
            Text(stringResource(Res.string.rubric_editor_delete_cancel), textAlign = TextAlign.Center)
        }
        OutlinedButton(
            onClick = onConfirm,
            modifier = buttonModifier,
            enabled = isConfirmEnabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(confirmLabel, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DialogButtons(confirmLabel: String, isConfirmEnabled: Boolean, onConfirm: () -> Unit, onCancel: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 40.dp), enabled = isConfirmEnabled) {
            // Unspecified when disabled: the button's disabled content colour applies instead of the error colour.
            Text(confirmLabel, color = if (isConfirmEnabled) MaterialTheme.colorScheme.error else Color.Unspecified)
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = onCancel, modifier = Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 24.dp)) {
            Text(stringResource(Res.string.rubric_editor_delete_cancel))
        }
    }
}

@Composable
private fun ConfirmContentPreview(darkTheme: Boolean, layout: CriteriaTreeLayout) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        ConfirmContent(
            title = "Remove Anna Becker?",
            body = "Their grades in this evaluation are deleted.",
            confirmLabel = "Remove",
            layout = layout,
            onConfirm = {},
            onCancel = {},
        )
    }
}

@Preview(widthDp = 320)
@Composable
private fun ConfirmContentPhoneLightPreview() = ConfirmContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 320)
@Composable
private fun ConfirmContentPhoneDarkPreview() = ConfirmContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 440)
@Composable
private fun ConfirmContentDesktopLightPreview() = ConfirmContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 440)
@Composable
private fun ConfirmContentDesktopDarkPreview() = ConfirmContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ConfirmContentLargeFontPreview() = ConfirmContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)
