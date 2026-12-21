package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.students.StudentRowItem
import de.felixlf.gradingscale2.features.classes.components.ChevronIcon
import de.felixlf.gradingscale2.features.classes.components.InitialsAvatar
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale

/** A student on the phone (board 58): avatar, name (wraps), "9b · Spanish club" / "No class", chevron; opens the sheet. */
@Composable
internal fun StudentRow(item: StudentRowItem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Above 150 % the decorative initials would leave a long surname less than one word per line; the name wins.
        if (!isLargeFontScale()) InitialsAvatar(initials = item.initials)
        Column(modifier = Modifier.weight(1f)) {
            StudentNameText(name = item.name, isNameMissing = item.isNameMissing)
            Text(
                text = studentClassesText(item.classesText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ChevronIcon()
    }
}

/** A student's name in 16/24; blank reads "Name missing" in italic error colour (spec §5.6). */
@Composable
internal fun StudentNameText(name: String, isNameMissing: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = nameOrMissing(name),
        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = if (isNameMissing) FontStyle.Italic else FontStyle.Normal),
        color = if (isNameMissing) MaterialTheme.colorScheme.error else Color.Unspecified,
        modifier = modifier,
    )
}

@Composable
private fun StudentRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column {
            StudentsPreviewData.allStudents.rows.take(2).forEach { StudentRow(item = it, onOpen = {}) }
            StudentRow(item = StudentRowItem("x", "", "?", null, isSelected = false), onOpen = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun StudentRowLightPreview() = StudentRowPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun StudentRowDarkPreview() = StudentRowPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentRowHugeFontPreview() = StudentRowPreview(darkTheme = false)
