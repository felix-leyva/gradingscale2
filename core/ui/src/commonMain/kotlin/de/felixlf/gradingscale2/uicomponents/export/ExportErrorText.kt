package de.felixlf.gradingscale2.uicomponents.export

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

/** Why a table did not get out of the app. Beside the buttons, which stay and try again. */
@Composable
fun ExportErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview(widthDp = 360)
@Composable
private fun ExportErrorTextPreview() = AppTheme(darkTheme = false) {
    Surface { ExportErrorText("The table could not be copied.") }
}
