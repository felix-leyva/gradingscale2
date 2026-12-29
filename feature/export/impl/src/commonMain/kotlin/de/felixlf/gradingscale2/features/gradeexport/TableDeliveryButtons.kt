package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_copy
import de.felixlf.gradingscale2.core.ui.resources.export_save_excel
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

private val ButtonMinHeight = 48.dp

/** The two ways out for a table, stacked on a phone and at the end of a dialog. Both retry after a failure. */
@Composable
internal fun TableDeliveryButtons(
    layout: AdaptiveLayout,
    enabled: Boolean,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SaveButton(enabled = enabled, onSave = onSave, modifier = Modifier.fillMaxWidth())
            CopyButton(enabled = enabled, onCopy = onCopy, modifier = Modifier.fillMaxWidth())
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CopyButton(enabled = enabled, onCopy = onCopy)
            SaveButton(enabled = enabled, onSave = onSave)
        }
    }
}

@Composable
private fun SaveButton(enabled: Boolean, onSave: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onSave, enabled = enabled, modifier = modifier.heightIn(min = ButtonMinHeight)) {
        Text(text = stringResource(Res.string.export_save_excel), textAlign = TextAlign.Center)
    }
}

@Composable
private fun CopyButton(enabled: Boolean, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onCopy,
        enabled = enabled,
        modifier = modifier.heightIn(min = ButtonMinHeight),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(text = stringResource(Res.string.export_copy), textAlign = TextAlign.Center)
    }
}

@Preview(widthDp = 360)
@Composable
private fun TableDeliveryButtonsPhonePreview() = AppTheme(darkTheme = false) {
    Surface { TableDeliveryButtons(layout = AdaptiveLayout.Phone, enabled = true, onSave = {}, onCopy = {}) }
}

@Preview(widthDp = 560)
@Composable
private fun TableDeliveryButtonsDesktopDisabledPreview() = AppTheme(darkTheme = true) {
    Surface { TableDeliveryButtons(layout = AdaptiveLayout.Desktop, enabled = false, onSave = {}, onCopy = {}) }
}
