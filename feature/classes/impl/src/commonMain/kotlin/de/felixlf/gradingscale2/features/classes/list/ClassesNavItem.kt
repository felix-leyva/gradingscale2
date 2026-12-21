package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * One pill of the desktop left navigation: title + meta, the selected one in the board's amber
 * (rubricColors.warningContainer) with selected semantics. [isNameMissing] shows the title in italic error colour.
 */
@Composable
internal fun ClassesNavItem(
    title: String,
    meta: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNameMissing: Boolean = false,
    icon: ImageVector? = null,
    minHeight: Dp = 56.dp,
) {
    val contentColor = if (isSelected) MaterialTheme.rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(50))
            .background(if (isSelected) MaterialTheme.rubricColors.warningContainer else Color.Transparent)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp)) }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    fontStyle = if (isNameMissing) FontStyle.Italic else FontStyle.Normal,
                ),
                color = if (isNameMissing) MaterialTheme.colorScheme.error else contentColor,
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ClassesNavItemPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.width(260.dp).padding(12.dp)) {
            ClassesNavItem(title = "9a", meta = "7 students · 1 evaluation", isSelected = false, onClick = {})
            ClassesNavItem(title = "9b", meta = "6 students · 2 evaluations", isSelected = true, onClick = {})
            ClassesNavItem(title = "Name missing", meta = "0 students", isSelected = false, onClick = {}, isNameMissing = true)
            ClassesNavItem(title = "All students", meta = "14 students", isSelected = false, onClick = {}, icon = Icons.Outlined.Groups)
        }
    }
}

@Preview
@Composable
private fun ClassesNavItemLightPreview() = ClassesNavItemPreview(darkTheme = false)

@Preview
@Composable
private fun ClassesNavItemDarkPreview() = ClassesNavItemPreview(darkTheme = true)
