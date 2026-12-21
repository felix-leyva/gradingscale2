package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_other_select_all
import de.felixlf.gradingscale2.entities.features.classes.addstudents.SelectAllItem
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "Select all from Spanish club (3)": checked when every visible student of the chosen class is picked. Phone: its own
 * 52 dp unfilled row above the candidates (canvas); desktop: the top line of the bordered card (surfaceContainerLow).
 */
@Composable
internal fun SelectAllRow(item: SelectAllItem, isDesktop: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isDesktop) 48.dp else 52.dp)
            .then(if (isDesktop) Modifier else Modifier.clip(RoundedCornerShape(12.dp)))
            .background(if (isDesktop) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent)
            .toggleable(value = item.isChecked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.isChecked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Text(
            text = stringResource(Res.string.classes_other_select_all, nameOrMissing(item.className), item.count),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun SelectAllRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectAllRow(SelectAllItem("Spanish club", 3, isChecked = false), isDesktop = false, onToggle = {})
            SelectAllRow(SelectAllItem("Spanish club", 3, isChecked = true), isDesktop = true, onToggle = {})
            SelectAllRow(SelectAllItem("", 2, isChecked = false), isDesktop = false, onToggle = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun SelectAllRowLightPreview() = SelectAllRowPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SelectAllRowHugeDarkPreview() = SelectAllRowPreview(darkTheme = true)
