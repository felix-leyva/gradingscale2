package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** An explanation beside the form, with at most one action. */
@Composable
internal fun ShareCard(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = containerColor) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(icon, contentDescription = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    title?.let { Text(text = it, style = MaterialTheme.typography.titleMedium) }
                    Text(text = text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            actionText?.let { TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(it) } }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareCardPreview() = AppTheme(darkTheme = false) {
    Surface { ShareCard(icon = Icons.Outlined.IosShare, title = "Title", text = "Others get a copy.", actionText = "Sign in") }
}
