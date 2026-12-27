package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_busy
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/** Stacked and full width on phones; side by side at the end of a dialog. */
@Composable
internal fun ExportStepButtons(
    layout: AdaptiveLayout,
    primaryText: String,
    onPrimary: () -> Unit,
    isPrimaryEnabled: Boolean = true,
    isBusy: Boolean = false,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
) {
    val primary: @Composable (Modifier) -> Unit = { PrimaryButton(primaryText, onPrimary, isPrimaryEnabled, isBusy, it) }
    val secondary: @Composable (Modifier) -> Unit = { modifier ->
        secondaryText?.let {
            TextButton(onClick = onSecondary, modifier = modifier.heightIn(min = 48.dp)) { Text(text = it, textAlign = TextAlign.Center) }
        }
    }
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            primary(Modifier.fillMaxWidth())
            secondary(Modifier.align(Alignment.CenterHorizontally))
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            secondary(Modifier)
            primary(Modifier)
        }
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean, isBusy: Boolean, modifier: Modifier) {
    Button(onClick = onClick, enabled = enabled && !isBusy, modifier = modifier.heightIn(min = 48.dp)) {
        if (isBusy) {
            val busy = stringResource(Res.string.data_export_busy)
            CircularProgressIndicator(modifier = Modifier.size(20.dp).semantics { contentDescription = busy }, strokeWidth = 2.dp)
        } else {
            Text(text = text, textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExportStepButtonsPhonePreview() = AppTheme(darkTheme = false) {
    Surface { ExportStepButtons(AdaptiveLayout.Phone, "Export", onPrimary = {}, secondaryText = "Cancel") }
}

@Preview(widthDp = 520)
@Composable
private fun ExportStepButtonsDesktopBusyPreview() = AppTheme(darkTheme = true) {
    Surface { ExportStepButtons(AdaptiveLayout.Desktop, "Export", onPrimary = {}, isBusy = true, secondaryText = "Cancel") }
}
