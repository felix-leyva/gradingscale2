package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_other_search_placeholder
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.features.classes.students.StudentSearchField
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop "Other classes" (board 63): the class list on the left; on the right the search, a bordered card with the
 * select-all line and the lazy candidate list (or the empty text), and the note about the hidden members.
 */
@Composable
internal fun OtherClassesTabContent(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit, modifier: Modifier = Modifier) {
    val picker = state.otherClasses
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
        ClassFilterList(filters = picker.filters, onFilter = { onCommand(AddStudentsCommand.Filter(it)) })
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudentSearchField(
                query = picker.query,
                onQueryChange = { onCommand(AddStudentsCommand.Search(it)) },
                placeholder = stringResource(Res.string.classes_other_search_placeholder),
                readOnly = state.isAdding,
            )
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .clip(shape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            ) {
                picker.selectAll?.let { selectAll ->
                    SelectAllRow(selectAll, isDesktop = true, onToggle = { onCommand(AddStudentsCommand.ToggleSelectAll) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                picker.empty?.let { empty ->
                    Surface(color = MaterialTheme.rubricColors.raisedCard) {
                        Text(
                            text = otherClassesEmptyText(empty, state.className),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        )
                    }
                }
                if (picker.candidates.isNotEmpty()) {
                    Surface(color = MaterialTheme.rubricColors.raisedCard) {
                        LazyColumn {
                            itemsIndexed(
                                picker.candidates,
                                key = { _, it -> "cand-" + it.studentId },
                                contentType = { _, _ -> "candidate" },
                            ) { index, item ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CandidateRow(
                                    item,
                                    isDesktop = true,
                                    onToggle = { onCommand(AddStudentsCommand.TogglePick(item.studentId)) },
                                )
                            }
                        }
                    }
                }
            }
            if (picker.hiddenMemberCount > 0) {
                Text(
                    text = hiddenMembersText(picker.hiddenMemberCount, state.className),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun OtherClassesTabContentPreview(darkTheme: Boolean, state: AddStudentsState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        OtherClassesTabContent(state = state, onCommand = {}, modifier = Modifier.padding(24.dp))
    }
}

@Preview(widthDp = 860, heightDp = 560)
@Composable
private fun OtherClassesTabContentBoard63Preview() = OtherClassesTabContentPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.board63,
)

@Preview(widthDp = 860, heightDp = 560)
@Composable
private fun OtherClassesTabContentNoMatchDarkPreview() = OtherClassesTabContentPreview(
    darkTheme = true,
    state = AddStudentsPreviewData.noMatch,
)
