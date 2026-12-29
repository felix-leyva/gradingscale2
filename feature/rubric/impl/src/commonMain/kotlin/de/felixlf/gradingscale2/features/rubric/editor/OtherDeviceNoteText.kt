package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_combined
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_criteria
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_descriptors
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_levels
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_subject
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_note_updated
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_another_device
import de.felixlf.gradingscale2.entities.features.rubric.editor.OtherDeviceNote
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** "Updated from Windows: name, criteria." It names the parts only (Felix, 2026-12-29), in the order of the screen. */
internal suspend fun otherDeviceNoteText(note: OtherDeviceNote): String {
    val device = note.deviceName ?: getString(Res.string.sync_changes_another_device)
    val parts = note.parts.sorted().map { getString(it.label()) }.joinToString()
    return getString(if (note.isCombined) Res.string.rubric_editor_note_combined else Res.string.rubric_editor_note_updated, device, parts)
}

private fun RubricPart.label(): StringResource = when (this) {
    RubricPart.Name -> Res.string.rubric_editor_note_name
    RubricPart.Subject -> Res.string.rubric_editor_note_subject
    RubricPart.Levels -> Res.string.rubric_editor_note_levels
    RubricPart.Criteria -> Res.string.rubric_editor_note_criteria
    RubricPart.Descriptors -> Res.string.rubric_editor_note_descriptors
}
