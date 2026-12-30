package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/** The way out of a window and, unless null, its action: stacked on phones; side by side at the end of a dialog. */
@Composable
internal fun WindowButtons(
    layout: AdaptiveLayout,
    dismissText: String,
    onDismiss: () -> Unit,
    action: (@Composable (Modifier) -> Unit)?,
) {
    val dismiss: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(onClick = onDismiss, modifier = modifier.heightIn(min = 48.dp)) { Text(dismissText) }
    }
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = Modifier.fillMaxWidth()) {
            action?.invoke(Modifier.fillMaxWidth().heightIn(min = 48.dp))
            dismiss(Modifier.align(Alignment.CenterHorizontally))
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            dismiss(Modifier)
            action?.invoke(Modifier.heightIn(min = 48.dp))
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun WindowButtonsPreview() = AppTheme(darkTheme = false) {
    Surface {
        WindowButtons(AdaptiveLayout.Phone, dismissText = "Cancel", onDismiss = {}) { modifier ->
            Button(onClick = {}, modifier = modifier) { Text("Send") }
        }
    }
}
