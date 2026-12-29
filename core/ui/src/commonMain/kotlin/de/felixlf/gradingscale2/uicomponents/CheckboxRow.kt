package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** A checkbox with its label and hint. The whole row toggles, so a screen reader hears both with the box. */
@Composable
fun CheckboxRow(title: String, hint: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CheckboxRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        CheckboxRow(
            title = "Include descriptions",
            hint = "What you wrote for each level of each criterion.",
            checked = true,
            enabled = true,
            onCheckedChange = {},
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun CheckboxRowLightPreview() = CheckboxRowPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun CheckboxRowDarkPreview() = CheckboxRowPreview(darkTheme = true)
