package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The phone screens' bottom bar: one full-width 48 dp pill with "+" above a divider ("New class", "Add students").
 * [buttonModifier] is for the pill alone.
 */
@Composable
internal fun FooterActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    buttonModifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(buttonModifier)
                    .semantics { contentDescription?.let { this.contentDescription = it } },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = text, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun FooterActionButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FooterActionButton(text = "New class", onClick = {})
        FooterActionButton(text = "Add students", onClick = {}, enabled = false)
    }
}

@Preview(widthDp = 360)
@Composable
private fun FooterActionButtonLightPreview() = FooterActionButtonPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun FooterActionButtonDarkPreview() = FooterActionButtonPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun FooterActionButtonHugeFontPreview() = FooterActionButtonPreview(darkTheme = false)
