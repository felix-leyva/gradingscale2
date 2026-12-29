package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

@Composable
internal fun ExportNote(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Preview(widthDp = 360)
@Composable
private fun ExportNotePreview() = AppTheme(darkTheme = false) {
    Surface { ExportNote("Unfinished students stay empty.") }
}
