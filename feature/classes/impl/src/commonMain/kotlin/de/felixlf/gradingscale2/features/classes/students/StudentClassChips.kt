package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_remove_member_cd
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.entities.features.classes.students.StudentClassChip
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * The student's classes as chips with × (phone 36 dp, desktop 32 dp), then "Add to a class" (boards 59/65). Removing
 * keeps the grades, so there is no confirmation (spec §5.4). The add picker's expansion is view state of the caller;
 * picking a class closes it on both layouts.
 */
@Composable
internal fun StudentClassChips(
    student: SelectedStudentState,
    layout: AdaptiveLayout,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onRemove: (classId: String) -> Unit,
    onAdd: (classId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    val studentName = nameOrMissing(student.name)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            student.classes.forEach { chip ->
                ClassChip(chip = chip, studentName = studentName, isDesktop = isDesktop, onRemove = { onRemove(chip.classId) })
            }
            AddToClassPicker(
                studentName = studentName,
                options = student.addToOptions,
                layout = layout,
                isExpanded = isAddToExpanded,
                onToggle = onToggleAddTo,
                onAdd = onAdd,
            )
        }
        if (!isDesktop && isAddToExpanded) {
            AddToClassPanel(
                options = student.addToOptions,
                onAdd = { classId ->
                    onToggleAddTo()
                    onAdd(classId)
                },
            )
        }
    }
}

/**
 * One class chip. The × is a 32 dp (phone) / 28 dp (desktop) box and the chips are 36 / 32 dp high, as on the boards
 * and approved in the plan (AC-12), below spec §10.4's 44 dp. The touch target still meets it: Compose widens the hit
 * area of a pointer-input node smaller than ViewConfiguration.minimumTouchTargetSize (48 dp) for touch input, and the
 * chips keep ≥ 8 dp gaps so those widened areas do not collide (the nearest node wins). The same holds for the
 * "Add to a class" chip and the phone panel's class buttons (36 dp). Mouse input on desktop is not widened.
 */
@Composable
private fun ClassChip(chip: StudentClassChip, studentName: String, isDesktop: Boolean, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val className = nameOrMissing(chip.name)
    Row(
        modifier = Modifier
            .heightIn(min = if (isDesktop) 32.dp else 36.dp)
            .background(MaterialTheme.rubricColors.raisedCard, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(start = if (isDesktop) 12.dp else 14.dp, end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = className,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                fontStyle = if (chip.isNameMissing) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (chip.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        val removeDescription = stringResource(Res.string.classes_remove_member_cd, studentName, className)
        Box(
            modifier = Modifier
                .size(if (isDesktop) 28.dp else 32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = removeDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (isDesktop) 14.dp else 16.dp),
            )
        }
    }
}

@Composable
private fun StudentClassChipsPreview(darkTheme: Boolean, layout: AdaptiveLayout, student: SelectedStudentState, isExpanded: Boolean) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            StudentClassChips(
                student = student,
                layout = layout,
                isAddToExpanded = isExpanded,
                onToggleAddTo = {},
                onRemove = {},
                onAdd = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }

@Preview(widthDp = 360)
@Composable
private fun StudentClassChipsPhoneLightPreview() =
    StudentClassChipsPreview(darkTheme = false, layout = AdaptiveLayout.Phone, student = StudentsPreviewData.lena, isExpanded = false)

@Preview(widthDp = 360)
@Composable
private fun StudentClassChipsPhoneOpenDarkPreview() =
    StudentClassChipsPreview(darkTheme = true, layout = AdaptiveLayout.Phone, student = StudentsPreviewData.ninaNoClass, isExpanded = true)

@Preview(widthDp = 440)
@Composable
private fun StudentClassChipsDesktopPreview() =
    StudentClassChipsPreview(darkTheme = false, layout = AdaptiveLayout.Desktop, student = StudentsPreviewData.lena, isExpanded = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentClassChipsHugeFontPreview() = StudentClassChipsPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    student = StudentsPreviewData.blankEveryClass,
    isExpanded = true,
)
