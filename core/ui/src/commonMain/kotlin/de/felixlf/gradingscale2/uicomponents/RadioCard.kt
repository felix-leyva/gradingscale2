package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * One choice as a card (boards 51/64, sync v2 09): 2 dp primary border + primaryContainer when selected, a 20 dp ring with
 * dot. Put the cards of a choice into one `selectableGroup`.
 */
@Composable
fun RadioCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(12.dp)
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.rubricColors.raisedCard)
            .border(2.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioRing(isSelected = isSelected)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = contentColor)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = contentColor)
        }
    }
}

@Composable
private fun RadioRing(isSelected: Boolean) {
    val ringColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(modifier = Modifier.size(20.dp).border(2.dp, ringColor, CircleShape), contentAlignment = Alignment.Center) {
        if (isSelected) Box(modifier = Modifier.size(10.dp).background(ringColor, CircleShape))
    }
}

@Composable
private fun RadioCardPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RadioCard("Start empty", "Add students afterwards: type, paste or pick them.", isSelected = false, onSelect = {})
            RadioCard(
                title = "Copy the students of a class",
                subtitle = "Same students under a new name, e.g. next school year.",
                isSelected = true,
                onSelect = {},
            )
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun RadioCardLightPreview() = RadioCardPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun RadioCardDarkPreview() = RadioCardPreview(darkTheme = true)
