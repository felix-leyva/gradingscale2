package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_n_students
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students
import de.felixlf.gradingscale2.core.ui.resources.classes_in_no_class
import de.felixlf.gradingscale2.core.ui.resources.classes_meta_pair
import de.felixlf.gradingscale2.core.ui.resources.classes_no_search_match
import de.felixlf.gradingscale2.core.ui.resources.classes_other_everyone_in
import de.felixlf.gradingscale2.core.ui.resources.classes_other_hidden_note
import de.felixlf.gradingscale2.core.ui.resources.classes_other_only_in
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_existing
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_names
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_new
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_existing
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_existing_archived
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_existing_none
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_namesake
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_new
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_note_skipped
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_preview
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_skipped
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.classes.addstudents.CandidateItem
import de.felixlf.gradingscale2.entities.features.classes.addstudents.OtherClassesEmpty
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PastePreview
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowItem
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowStatus
import de.felixlf.gradingscale2.entities.features.classes.addstudents.StudentClassesLine
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * The Add students wording, in one place so both windows say the same: a student's other classes ("in 9a, Spanish
 * club" on a paste row, "9a · Spanish club" on a candidate), the summary line, the empty and hidden-members notes and
 * the button label. Archived class names already contain " · ", so they are always joined with ", " (plan §8).
 */

private const val ACTIVE_ROW_SEPARATOR = ", "
private const val CANDIDATE_SEPARATOR = " · "
private const val ARCHIVED_SEPARATOR = ", "

/** The note under a paste row: New, the namesake override, Existing (OQ-9 b) or Skipped. */
@Composable
internal fun pasteRowNote(item: PasteRowItem, className: String): String = when (val status = item.status) {
    is PasteRowStatus.New -> stringResource(
        if (status.hasSameNameStudent) Res.string.classes_paste_note_namesake else Res.string.classes_paste_note_new,
    )
    is PasteRowStatus.Existing -> when (val classes = status.classes) {
        is StudentClassesLine.Active -> stringResource(
            Res.string.classes_paste_note_existing,
            joinedNames(classes.names, ACTIVE_ROW_SEPARATOR),
        )
        is StudentClassesLine.OnlyArchived ->
            stringResource(Res.string.classes_paste_note_existing_archived, joinedNames(classes.names, ARCHIVED_SEPARATOR))
        StudentClassesLine.None -> stringResource(Res.string.classes_paste_note_existing_none)
    }
    PasteRowStatus.Skipped -> stringResource(Res.string.classes_paste_note_skipped, nameOrMissing(className))
}

/** The classes line of a candidate row (canvas cands). */
@Composable
internal fun candidateClassesText(classes: StudentClassesLine): String = when (classes) {
    is StudentClassesLine.Active -> joinedNames(classes.names, CANDIDATE_SEPARATOR)
    is StudentClassesLine.OnlyArchived -> stringResource(Res.string.classes_other_only_in, joinedNames(classes.names, ARCHIVED_SEPARATOR))
    StudentClassesLine.None -> stringResource(Res.string.classes_in_no_class)
}

/** "4 NAMES · 2 NEW · 1 EXISTING · 1 SKIPPED" (zero parts dropped); the desktop prefixes "PREVIEW", alone when empty. */
@Composable
internal fun pasteSummaryText(preview: PastePreview, isDesktop: Boolean): String {
    val parts = listOfNotNull(
        stringResource(Res.string.classes_paste_preview).takeIf { isDesktop },
        pluralStringResource(Res.plurals.classes_paste_names, preview.nameCount, preview.nameCount).takeIf { preview.hasRows },
        pluralStringResource(Res.plurals.classes_paste_new, preview.newCount, preview.newCount).takeIf { preview.newCount > 0 },
        pluralStringResource(
            Res.plurals.classes_paste_existing,
            preview.existingCount,
            preview.existingCount,
        ).takeIf { preview.existingCount > 0 },
        pluralStringResource(
            Res.plurals.classes_paste_skipped,
            preview.skippedCount,
            preview.skippedCount,
        ).takeIf { preview.skippedCount > 0 },
    )
    // classes_meta_pair ("%1$s · %2$s") with empty arguments is its separator, so translations keep their own.
    return parts.joinToString(stringResource(Res.string.classes_meta_pair, "", ""))
}

@Composable
internal fun otherClassesEmptyText(empty: OtherClassesEmpty, className: String): String = when (empty) {
    is OtherClassesEmpty.NoMatch -> stringResource(Res.string.classes_no_search_match, empty.query)
    OtherClassesEmpty.EveryoneAlreadyIn -> stringResource(Res.string.classes_other_everyone_in, nameOrMissing(className))
}

@Composable
internal fun hiddenMembersText(count: Int, className: String): String =
    pluralStringResource(Res.plurals.classes_other_hidden_note, count, count, nameOrMissing(className))

/** "Add 3 students"; at 0 the disabled button reads "Add students" (canvas). */
@Composable
internal fun addButtonLabel(addCount: Int): String =
    if (addCount > 0) {
        pluralStringResource(
            Res.plurals.classes_add_n_students,
            addCount,
            addCount,
        )
    } else {
        stringResource(Res.string.classes_add_students)
    }

@Composable
private fun joinedNames(names: ImmutableList<String>, separator: String): String {
    val missing = stringResource(Res.string.rubric_criteria_name_missing)
    return names.joinToString(separator) { it.ifBlank { missing } }
}

private val wordingLines = persistentListOf(
    StudentClassesLine.Active(persistentListOf("9a", "Spanish club")),
    StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26", "7a · 2024/25")),
    StudentClassesLine.None,
)

/** Each StudentClassesLine on both tabs: an Existing paste row and a candidate row. */
@Composable
private fun StudentClassesLineWordingPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            wordingLines.forEachIndexed { index, line ->
                PastePreviewRow(
                    PasteRowItem(index, "Sofia Wolf", PasteRowStatus.Existing("sofia", line)),
                    "9b",
                    isDesktop = false,
                    onToggle = {},
                )
                CandidateRow(CandidateItem("sofia", "Sofia Wolf", line, isSelected = index == 0), isDesktop = false, onToggle = {})
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun StudentClassesLineWordingLightPreview() = StudentClassesLineWordingPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentClassesLineWordingHugeDarkPreview() = StudentClassesLineWordingPreview(darkTheme = true)
