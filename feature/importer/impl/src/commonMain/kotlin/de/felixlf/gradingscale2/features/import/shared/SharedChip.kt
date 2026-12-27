package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** A short fact about a shared item; it does nothing on a tap. */
@Composable
internal fun SharedChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.rubricColors.warningContainer,
        contentColor = MaterialTheme.rubricColors.onWarningContainer,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(16.dp)) }
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Preview
@Composable
private fun SharedChipPreview() = AppTheme(darkTheme = false) { SharedChip("Germany · Berlin") }
