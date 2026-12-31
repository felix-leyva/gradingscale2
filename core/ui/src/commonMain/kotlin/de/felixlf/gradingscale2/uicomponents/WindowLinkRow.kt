package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** What Material gives the text of a button that is off. */
private const val DISABLED_ALPHA = 0.38f

/**
 * Title at the start and value at the end, with room between them even when they only just fit: then the value takes the
 * next line, whole. `SpaceBetween` alone lets the two touch.
 */
private val ApartWithGap = object : Arrangement.Horizontal {
    override val spacing = 8.dp

    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) =
        with(Arrangement.SpaceBetween) { arrange(totalSize, sizes, layoutDirection, outPositions) }
}

/** A way on from a window, with its current value where there is one. Rows stand below each other, each with a line above it. */
@Composable
fun WindowLinkRow(icon: ImageVector, title: String, value: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 56.dp).padding(vertical = 8.dp).alpha(if (enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = ApartWithGap,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(hyphens = Hyphens.Auto))
                value?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun WindowLinkRowPreview() = AppTheme(darkTheme = false) {
    Surface { WindowLinkRow(Icons.Outlined.IosShare, "My shared items", "2", onClick = {}) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun WindowLinkRowDarkPreview() = AppTheme(darkTheme = true) {
    Surface { WindowLinkRow(Icons.Outlined.IosShare, "Ways to sign in", "Google, Email and password", onClick = {}) }
}

@Preview(widthDp = 390)
@Composable
private fun WindowLinkRowDisabledPreview() = AppTheme(darkTheme = false) {
    Surface { WindowLinkRow(Icons.Outlined.IosShare, "My shared items", enabled = false, onClick = {}) }
}
