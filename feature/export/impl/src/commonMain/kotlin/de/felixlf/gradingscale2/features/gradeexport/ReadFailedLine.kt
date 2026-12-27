package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_error_not_read
import de.felixlf.gradingscale2.core.ui.resources.export_error_retry
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.export.ExportErrorText
import org.jetbrains.compose.resources.stringResource

/** The grades could not be read, so there is nothing to save or copy yet. */
@Composable
internal fun ReadFailedLine(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ExportErrorText(text = stringResource(Res.string.export_error_not_read))
        TextButton(onClick = onRetry) { Text(stringResource(Res.string.export_error_retry)) }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ReadFailedLinePreview() = AppTheme(darkTheme = true) {
    Surface { ReadFailedLine(onRetry = {}) }
}
