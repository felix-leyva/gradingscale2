package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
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

@Composable
internal fun CountryRow(country: CountryOption, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = country.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Preview(widthDp = 320)
@Composable
private fun CountryRowSelectedPreview() = AppTheme(darkTheme = false) {
    Surface {
        CountryRow(CountryOption("GS", "South Georgia & South Sandwich Islands"), isSelected = true, onClick = {})
    }
}

@Preview(widthDp = 390)
@Composable
private fun CountryRowDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        CountryRow(CountryOption("DE", "Germany"), isSelected = false, onClick = {})
    }
}
