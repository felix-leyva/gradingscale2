package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.addstudents.CandidateItem
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * One student of Other classes: the whole row is the checkbox (the box itself only shows the state). Phone (board 55):
 * a 56 dp rounded row, classes under the name, filled teal only when picked. Desktop (board 63): a 52 dp line inside the bordered card,
 * classes on the right, moving under the name when the text is large.
 */
@Composable
internal fun CandidateRow(item: CandidateItem, isDesktop: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val contentColor = if (item.isSelected) colors.onPrimaryContainer else colors.onSurface
    val background = if (item.isSelected) colors.primaryContainer else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isDesktop) 52.dp else 56.dp)
            .then(if (isDesktop) Modifier else Modifier.clip(RoundedCornerShape(12.dp)))
            .background(background)
            .toggleable(value = item.isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.isSelected, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        val name: @Composable (Modifier) -> Unit = { textModifier ->
            Text(
                text = nameOrMissing(item.name),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = if (item.isNameMissing) FontStyle.Italic else FontStyle.Normal),
                color = if (item.isNameMissing) colors.error else contentColor,
                modifier = textModifier,
            )
        }
        val classesColor = if (item.isSelected) contentColor else colors.onSurfaceVariant
        if (isDesktop) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                name(Modifier.weight(1f))
                Text(
                    text = candidateClassesText(item.classes),
                    style = MaterialTheme.typography.bodySmall,
                    color = classesColor,
                    textAlign = TextAlign.End,
                )
            }
        } else {
            Column(modifier = Modifier.weight(1f)) {
                name(Modifier)
                Text(text = candidateClassesText(item.classes), style = MaterialTheme.typography.bodySmall, color = classesColor)
            }
        }
    }
}

@Composable
private fun CandidateRowPreview(darkTheme: Boolean, isDesktop: Boolean = false) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (isDesktop) MaterialTheme.rubricColors.raisedCard else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AddStudentsPreviewData.allCandidates.forEach { CandidateRow(it, isDesktop = isDesktop, onToggle = {}) }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun CandidateRowLightPreview() = CandidateRowPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CandidateRowHugeDarkPreview() = CandidateRowPreview(darkTheme = true)

@Preview(widthDp = 520)
@Composable
private fun CandidateRowDesktopPreview() = CandidateRowPreview(darkTheme = false, isDesktop = true)
