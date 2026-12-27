package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_placeholder
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_placeholder_desktop
import de.felixlf.gradingscale2.core.ui.resources.classes_suggestions_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * The whole quick add as one Column: the desktop table footer. The phone draws the same parts as segments of its
 * Students card (QuickAddGroup).
 */
@Composable
internal fun QuickAddSection(uiState: ClassUIState, onCommand: (ClassCommand) -> Unit, isDesktop: Boolean, modifier: Modifier = Modifier) {
    val fieldFocus = remember { FocusRequester() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ClassQuickAddField(uiState, onCommand, isDesktop, modifier = Modifier.focusRequester(fieldFocus))
        if (uiState.quickAdd.showsSuggestions) QuickAddSuggestions(uiState, onCommand, fieldFocus)
        QuickAddHintText(hint = uiState.quickAdd.hint, isDesktop = isDesktop)
    }
}

/** The quick-add field wired to the class commands (placeholder and description per layout). */
@Composable
internal fun ClassQuickAddField(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    isDesktop: Boolean,
    modifier: Modifier = Modifier,
) {
    QuickAddField(
        query = uiState.quickAdd.query,
        clearCount = uiState.quickAdd.clearCount,
        onQueryChange = { onCommand(ClassCommand.QuickAddQueryChanged(it)) },
        onSubmit = { onCommand(ClassCommand.QuickAddSubmit) },
        placeholder = stringResource(
            if (isDesktop) Res.string.classes_quick_add_placeholder_desktop else Res.string.classes_quick_add_placeholder,
        ),
        contentDescription = stringResource(Res.string.classes_quick_add_cd, nameOrMissing(uiState.name)),
        modifier = modifier,
    )
}

/**
 * The suggestion rows and the new-student row as one semantics group "Suggestions" (AC-8), phone and desktop. A press
 * leaves the focus where it is ([leaveFocusOnPress]), so a row has it only through a keyboard; that row goes with its
 * add, and the focus returns to the field ([fieldFocus]).
 */
@Composable
internal fun QuickAddSuggestions(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    fieldFocus: FocusRequester,
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
) {
    val suggestionsLabel = stringResource(Res.string.classes_suggestions_cd)
    var hasFocus by remember { mutableStateOf(false) }
    val add = { command: ClassCommand ->
        if (hasFocus) fieldFocus.requestFocus()
        onCommand(command)
    }
    Column(modifier = modifier.onFocusChanged { hasFocus = it.hasFocus }.semantics { contentDescription = suggestionsLabel }) {
        uiState.quickAdd.suggestions.forEach { item ->
            SuggestionRow(item = item, onAdd = { add(ClassCommand.AddSuggestion(item.studentId)) }, modifier = rowModifier)
        }
        NewStudentRow(
            query = uiState.quickAdd.query,
            className = uiState.name,
            isBlocked = uiState.quickAdd.isNewRowBlocked,
            onAddNew = { add(ClassCommand.QuickAddNew) },
            modifier = rowModifier,
        )
    }
}

@Composable
private fun QuickAddSectionPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        QuickAddSection(uiState = uiState, onCommand = {}, isDesktop = true, modifier = Modifier.padding(12.dp))
    }
}

@Preview(widthDp = 600)
@Composable
private fun QuickAddSectionIdlePreview() = QuickAddSectionPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 600)
@Composable
private fun QuickAddSectionTypedDarkPreview() = QuickAddSectionPreview(darkTheme = true, uiState = ClassesPreviewData.quickAddSo)
