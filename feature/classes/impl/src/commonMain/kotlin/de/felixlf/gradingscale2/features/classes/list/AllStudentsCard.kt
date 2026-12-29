package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students_meta
import de.felixlf.gradingscale2.features.classes.components.ChevronIcon
import de.felixlf.gradingscale2.features.classes.components.classCountAfterPrepositionText
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** "All students · 14 students in 3 classes" below the class cards (board 50): flat surfaceContainer, no outline. */
@Composable
internal fun AllStudentsCard(studentCount: Int, activeClassCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Groups,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(Res.string.classes_all_students), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(
                    Res.string.classes_all_students_meta,
                    studentCountText(studentCount),
                    classCountAfterPrepositionText(activeClassCount),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ChevronIcon()
    }
}

@Composable
private fun AllStudentsCardPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AllStudentsCard(studentCount = 14, activeClassCount = 3, onClick = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun AllStudentsCardLightPreview() = AllStudentsCardPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun AllStudentsCardDarkPreview() = AllStudentsCardPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AllStudentsCardHugeFontPreview() = AllStudentsCardPreview(darkTheme = false)
