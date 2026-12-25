package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_other_search_placeholder
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.features.classes.students.StudentSearchField
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import org.jetbrains.compose.resources.stringResource

/**
 * Boards 54 / 55 / 68: header, one keyed lazy list (tabs, then the visible tab's parts) and the pinned footer. Rows
 * are keyed by their paste index, because a paste may hold the same name twice. Sections are 12 dp apart, rows 4 dp.
 * Header and footer give way to the fields while the keyboard leaves no room: the title has two lines at 200 % text, too
 * much for [KeyboardRoom.Short].
 */
@Composable
internal fun AddStudentsPhoneSheet(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit, modifier: Modifier = Modifier) {
    val isFull = currentKeyboardRoom() == KeyboardRoom.Full
    Column(modifier = modifier.fillMaxWidth()) {
        if (isFull) AddStudentsHeader(state = state, isDesktop = false, onClose = { onCommand(AddStudentsCommand.Close) })
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "tabs", contentType = "tabs") {
                AddStudentsTabRow(tab = state.tab, isDesktop = false, onSelect = { onCommand(AddStudentsCommand.SelectTab(it)) })
            }
            when (state.tab) {
                AddStudentsTab.TypeOrPaste -> pasteTabItems(state, onCommand)
                AddStudentsTab.OtherClasses -> otherClassesTabItems(state, onCommand)
            }
        }
        if (isFull) {
            AddStudentsFooter(state = state, isDesktop = false, onConfirm = { onCommand(AddStudentsCommand.Confirm) }, onCancel = {
                onCommand(AddStudentsCommand.Close)
            })
        }
    }
}

/** The 4 dp row gap plus this makes the 12 dp between sections. */
private val SectionGap = 8.dp

private fun LazyListScope.pasteTabItems(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit) {
    val preview = state.paste
    item(key = "paste-field", contentType = "paste-field") {
        PasteNamesField(
            initialText = preview.text,
            onTextChange = { onCommand(AddStudentsCommand.EditPaste(it)) },
            isDesktop = false,
            readOnly = state.isAdding,
            modifier = Modifier.padding(top = SectionGap),
        )
    }
    if (!preview.hasRows) return
    item(key = "summary", contentType = "summary") {
        PasteSummaryText(preview, isDesktop = false, modifier = Modifier.padding(top = SectionGap))
    }
    items(preview.rows, key = { "row-" + it.index }, contentType = { "paste-row" }) { row ->
        PastePreviewRow(
            item = row,
            className = state.className,
            isDesktop = false,
            onToggle = { onCommand(AddStudentsCommand.ToggleDifferentPerson(row.index, row.name)) },
        )
    }
}

private fun LazyListScope.otherClassesTabItems(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit) {
    val picker = state.otherClasses
    item(key = "search", contentType = "search") {
        StudentSearchField(
            query = picker.query,
            onQueryChange = { onCommand(AddStudentsCommand.Search(it)) },
            modifier = Modifier.padding(top = SectionGap),
            placeholder = stringResource(Res.string.classes_other_search_placeholder),
            readOnly = state.isAdding,
        )
    }
    item(key = "filters", contentType = "filters") {
        ClassFilterChips(filters = picker.filters, onFilter = {
            onCommand(AddStudentsCommand.Filter(it))
        }, modifier = Modifier.padding(top = SectionGap))
    }
    picker.selectAll?.let { selectAll ->
        item(key = "select-all", contentType = "select-all") {
            SelectAllRow(selectAll, isDesktop = false, onToggle = {
                onCommand(AddStudentsCommand.ToggleSelectAll)
            }, modifier = Modifier.padding(top = SectionGap))
        }
    }
    items(picker.candidates, key = { "cand-" + it.studentId }, contentType = { "candidate" }) { item ->
        CandidateRow(item, isDesktop = false, onToggle = { onCommand(AddStudentsCommand.TogglePick(item.studentId)) })
    }
    picker.empty?.let { empty ->
        item(key = "empty", contentType = "empty") {
            Text(
                text = otherClassesEmptyText(empty, state.className),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = SectionGap),
            )
        }
    }
    if (picker.hiddenMemberCount > 0) {
        item(key = "note", contentType = "note") {
            Text(
                text = hiddenMembersText(picker.hiddenMemberCount, state.className),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = SectionGap),
            )
        }
    }
}

@Composable
private fun AddStudentsPhoneSheetPreview(darkTheme: Boolean, state: AddStudentsState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        AddStudentsPhoneSheet(state = state, onCommand = {})
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetBoard54Preview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.board54)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetBoard68Preview() = AddStudentsPhoneSheetPreview(darkTheme = true, state = AddStudentsPreviewData.board54)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetEmptyPreview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.emptyPaste)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetOverriddenPreview() = AddStudentsPhoneSheetPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.overridden,
)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetFailedPreview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.failed)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetBoard55Preview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.board55)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetNoMatchPreview() = AddStudentsPhoneSheetPreview(darkTheme = true, state = AddStudentsPreviewData.noMatch)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetEveryoneInPreview() = AddStudentsPhoneSheetPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.everyoneIn,
)

@Preview(widthDp = 320, heightDp = 1400, fontScale = 2f)
@Composable
private fun AddStudentsPhoneSheetHugePreview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.board54)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AddStudentsPhoneSheetAddingPreview() = AddStudentsPhoneSheetPreview(darkTheme = false, state = AddStudentsPreviewData.adding)
