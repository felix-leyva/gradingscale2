package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_already_in_every_class
import de.felixlf.gradingscale2.entities.features.classes.students.StudentClassChip
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Phone: the inline panel of class buttons under the chips (canvas addToOpen); empty → "Already in every class." */
@Composable
internal fun AddToClassPanel(options: ImmutableList<StudentClassChip>, onAdd: (classId: String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (options.isEmpty()) {
            Text(
                text = stringResource(Res.string.classes_already_in_every_class),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(6.dp),
            )
        }
        options.forEach { option ->
            Text(
                text = nameOrMissing(option.name),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.rubricColors.raisedCard)
                    .clickable(role = Role.Button) { onAdd(option.classId) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun AddToClassPanelPreview(darkTheme: Boolean, options: ImmutableList<StudentClassChip>) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        AddToClassPanel(options = options, onAdd = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun AddToClassPanelLightPreview() = AddToClassPanelPreview(
    darkTheme = false,
    options = StudentsPreviewData.ninaNoClass.addToOptions,
)

@Preview(widthDp = 360)
@Composable
private fun AddToClassPanelEveryClassDarkPreview() =
    AddToClassPanelPreview(darkTheme = true, options = StudentsPreviewData.blankEveryClass.addToOptions)
