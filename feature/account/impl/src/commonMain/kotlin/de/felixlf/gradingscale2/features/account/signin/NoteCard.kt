package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** A quiet explanation beside a form. */
@Composable
internal fun NoteCard(icon: ImageVector, text: String, title: String? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                title?.let { Text(text = it, style = MaterialTheme.typography.titleMedium) }
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun NoteCardPreview() = AppTheme(darkTheme = false) {
    Surface { NoteCard(icon = Icons.Outlined.Email, text = "We send a link to this address.") }
}
