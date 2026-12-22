package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_to_class
import de.felixlf.gradingscale2.core.ui.resources.classes_add_to_class_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_already_in_every_class
import de.felixlf.gradingscale2.entities.features.classes.students.StudentClassChip
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.dashedBorder
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * "+ Add to a class": a dashed chip. Desktop opens a dropdown of the active classes the student is not in (spec §6,
 * board 65); on the phone the chip only toggles, and the caller shows [AddToClassPanel] below the chips (canvas).
 * Picking a class closes the picker.
 */
@Composable
internal fun AddToClassPicker(
    studentName: String,
    options: ImmutableList<StudentClassChip>,
    layout: AdaptiveLayout,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onAdd: (classId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    Box(modifier = modifier) {
        AddToClassChip(studentName = studentName, isDesktop = isDesktop, isExpanded = isExpanded, onToggle = onToggle)
        if (isDesktop) {
            DropdownMenu(expanded = isExpanded, onDismissRequest = onToggle) {
                if (options.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.classes_already_in_every_class)) },
                        onClick = onToggle,
                        enabled = false,
                    )
                }
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text = nameOrMissing(option.name), style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            onToggle()
                            onAdd(option.classId)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddToClassChip(studentName: String, isDesktop: Boolean, isExpanded: Boolean, onToggle: () -> Unit) {
    val description = stringResource(Res.string.classes_add_to_class_cd, studentName)
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .heightIn(min = if (isDesktop) 32.dp else 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .dashedBorder(MaterialTheme.colorScheme.outline, 8.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                contentDescription = description
                if (isExpanded) collapse { onToggle().let { true } } else expand { onToggle().let { true } }
            }
            .padding(start = 10.dp, end = if (isDesktop) 8.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(Res.string.classes_add_to_class),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = color,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        if (isDesktop) Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AddToClassPickerPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AddToClassPicker("Lena Hoffmann", StudentsPreviewData.lena.addToOptions, AdaptiveLayout.Phone, true, {}, {})
            AddToClassPicker("Lena Hoffmann", StudentsPreviewData.lena.addToOptions, AdaptiveLayout.Desktop, false, {}, {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun AddToClassPickerLightPreview() = AddToClassPickerPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun AddToClassPickerDarkPreview() = AddToClassPickerPreview(darkTheme = true)
