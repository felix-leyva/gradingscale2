package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_export
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Opens "Export results" for the whole evaluation, not only for the student on the screen. */
@Composable
internal fun GradingExportButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, contentPadding = PaddingValues(start = 14.dp, end = 20.dp), modifier = modifier) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(Res.string.rubric_grading_desktop_export),
            style = desktopTextStyle(14, 20, FontWeight.Medium),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun GradingExportButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        GradingExportButton(onClick = {})
    }
}

@Preview
@Composable
private fun GradingExportButtonLightPreview() = GradingExportButtonPreview(darkTheme = false)

@Preview
@Composable
private fun GradingExportButtonDarkPreview() = GradingExportButtonPreview(darkTheme = true)
