package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** A card below the criteria; with [onClick] it leads further and shows an arrow. */
@Composable
internal fun SharedInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val card = modifier.fillMaxWidth()
    val shape = MaterialTheme.shapes.medium
    val color = MaterialTheme.colorScheme.surface
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    // Two calls: a disabled clickable Surface is read as "disabled".
    if (onClick == null) {
        Surface(modifier = card, shape = shape, color = color, border = border) {
            InfoCardContent(icon, title, subtitle, hasArrow = false)
        }
    } else {
        Surface(onClick = onClick, modifier = card, shape = shape, color = color, border = border) {
            InfoCardContent(icon, title, subtitle, hasArrow = true)
        }
    }
}

@Composable
private fun InfoCardContent(icon: ImageVector, title: String, subtitle: String, hasArrow: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {}.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = muted)
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        if (hasArrow) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = muted)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedInfoCardPreview() = AppTheme(darkTheme = false) {
    SharedInfoCard(Icons.Rounded.Edit, "Descriptors", "32 of 36 written", onClick = {})
}
