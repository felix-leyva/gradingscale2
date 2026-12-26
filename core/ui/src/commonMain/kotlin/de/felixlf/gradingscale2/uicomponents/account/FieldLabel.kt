package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

@Composable
internal fun FieldLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Preview
@Composable
private fun FieldLabelPreview() = AppTheme(darkTheme = false) { Surface { FieldLabel("Email") } }
