package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

private val MAX_TEXT_WIDTH = 420.dp

/**
 * A whole screen or pane with nothing in it: why, and what comes next. It scrolls, because on a phone on its side with
 * large text the [action] would be cut off.
 */
@Composable
fun EmptyStateContent(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        EmptyStateIcon(icon)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
        )
        action?.invoke()
    }
}

@Composable
private fun EmptyStateIcon(icon: ImageVector) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(72.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun EmptyStateContentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        EmptyStateContent(
            icon = Icons.AutoMirrored.Filled.ViewList,
            title = "No grade scales",
            description = "Create your own grade scale here, or import one.",
            action = { Button(onClick = {}) { Text("Add New Grade Scale") } },
        )
    }
}

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun EmptyStateContentLightPreview() = EmptyStateContentPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun EmptyStateContentDarkPreview() = EmptyStateContentPreview(darkTheme = true)

@Preview(widthDp = 640, heightDp = 320, fontScale = 2f)
@Composable
private fun EmptyStateContentLowWindowHugeFontPreview() = EmptyStateContentPreview(darkTheme = false)
