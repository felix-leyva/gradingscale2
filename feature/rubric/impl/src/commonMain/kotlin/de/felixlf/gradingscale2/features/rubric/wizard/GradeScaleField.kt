package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_none
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummaryBuilder
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.scales
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The "Grading scale" field of the wizard's Basics step and of the editor (#20). Desktop: an exposed dropdown whose
 * menu handles Esc itself (it only closes the menu). Phone: the same anchor only asks the host to open the scale sheet,
 * so [isExpanded] stays false there. [isLocked] (editor, rubric in use): disabled, a lock instead of the chevron and
 * [lockedNote] underneath, so the teacher learns why and what to do instead. [enabled] false (editor, an action is
 * running) only stops it from opening, without the lock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeScaleField(
    gradeScales: ImmutableList<GradeScale>,
    selected: GradeScale?,
    isExpanded: Boolean,
    showsMenu: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (gradeScaleId: String) -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    lockedNote: String? = null,
    enabled: Boolean = true,
) {
    val label = stringResource(Res.string.rubric_wizard_scale_label)
    val isOpenable = gradeScales.isNotEmpty() && !isLocked && enabled
    val menuExpanded = showsMenu && isExpanded && isOpenable
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showsMenu) Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExposedDropdownMenuBox(
            expanded = menuExpanded,
            onExpandedChange = { expanded -> if (isOpenable) onExpandedChange(expanded) },
        ) {
            OutlinedTextField(
                value = selected?.gradeScaleName ?: stringResource(Res.string.rubric_wizard_scale_none),
                onValueChange = {},
                readOnly = true,
                // Not single-line: long scale names ("KMK-Standard Oberstufe …") wrap instead of being cut (spec §11).
                singleLine = false,
                label = if (showsMenu) null else ({ Text(label) }),
                trailingIcon = {
                    if (isLocked) LockIcon(size = 20.dp) else ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded)
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = valueColor(isLocked || !enabled)),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { if (isLocked || !enabled) disabled() }
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = isOpenable),
            )
            if (showsMenu) {
                ExposedDropdownMenu(expanded = menuExpanded, onDismissRequest = { onExpandedChange(false) }) {
                    gradeScales.forEach { gradeScale ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(text = gradeScale.gradeScaleName, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = gradeScaleOptionText(GradeScaleSummaryBuilder.build(gradeScale)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                onSelect(gradeScale.id)
                                onExpandedChange(false)
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                    }
                }
            }
        }
        if (isLocked && lockedNote != null) LockedNote(text = lockedNote, showsIcon = showsMenu)
    }
}

@Composable
private fun valueColor(isLocked: Boolean): Color =
    if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface

@Composable
private fun LockIcon(size: Dp, modifier: Modifier = Modifier) = Icon(
    imageVector = Icons.Outlined.Lock,
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.size(size),
)

/** Phone: plain text under the field (board); desktop: a 14 dp lock in front, as next to the native select. */
@Composable
private fun LockedNote(text: String, showsIcon: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = if (showsIcon) 0.dp else 4.dp)) {
        if (showsIcon) LockIcon(size = 14.dp, modifier = Modifier.padding(top = 1.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GradeScaleFieldPreview(darkTheme: Boolean, showsMenu: Boolean, isLocked: Boolean = false) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        GradeScaleField(
            gradeScales = scales,
            selected = scales.first(),
            isExpanded = false,
            showsMenu = showsMenu,
            onExpandedChange = {},
            onSelect = {},
            modifier = Modifier.padding(16.dp),
            isLocked = isLocked,
            lockedNote = stringResource(Res.string.rubric_editor_scale_locked),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeScaleFieldPhoneLightPreview() = GradeScaleFieldPreview(darkTheme = false, showsMenu = false)

@Preview(widthDp = 680)
@Composable
private fun GradeScaleFieldDesktopDarkPreview() = GradeScaleFieldPreview(darkTheme = true, showsMenu = true)

@Preview(widthDp = 390)
@Composable
private fun GradeScaleFieldPhoneLockedLightPreview() = GradeScaleFieldPreview(darkTheme = false, showsMenu = false, isLocked = true)

@Preview(widthDp = 440)
@Composable
private fun GradeScaleFieldDesktopLockedDarkPreview() = GradeScaleFieldPreview(darkTheme = true, showsMenu = true, isLocked = true)

@Preview(widthDp = 320, fontScale = 2.0f)
@Composable
private fun GradeScaleFieldPhoneLockedLargeFontPreview() = GradeScaleFieldPreview(darkTheme = false, showsMenu = false, isLocked = true)
