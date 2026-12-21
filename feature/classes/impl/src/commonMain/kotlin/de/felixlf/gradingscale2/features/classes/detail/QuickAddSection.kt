package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * The whole quick add as one Column: the desktop table footer. The phone emits the same parts as separate lazy items
 * (StudentsCard), so its field keeps its item key while the suggestions change.
 */
@Composable
internal fun QuickAddSection(uiState: ClassUIState, onCommand: (ClassCommand) -> Unit, isDesktop: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ClassQuickAddField(uiState, onCommand, isDesktop)
        if (uiState.quickAdd.showsSuggestions) QuickAddSuggestions(uiState, onCommand)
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
        onQueryChange = { onCommand(ClassCommand.QuickAddQueryChanged(it)) },
        onSubmit = { onCommand(ClassCommand.QuickAddSubmit) },
        placeholder = stringResource(
            if (isDesktop) Res.string.classes_quick_add_placeholder_desktop else Res.string.classes_quick_add_placeholder,
        ),
        contentDescription = stringResource(Res.string.classes_quick_add_cd, nameOrMissing(uiState.name)),
        modifier = modifier,
    )
}

/** The suggestion rows and the new-student row as one semantics group "Suggestions" (AC-8), phone and desktop. */
@Composable
internal fun QuickAddSuggestions(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
) {
    val suggestionsLabel = stringResource(Res.string.classes_suggestions_cd)
    Column(modifier = modifier.semantics { contentDescription = suggestionsLabel }) {
        uiState.quickAdd.suggestions.forEach { item ->
            SuggestionRow(item = item, onAdd = { onCommand(ClassCommand.AddSuggestion(item.studentId)) }, modifier = rowModifier)
        }
        NewStudentRow(
            query = uiState.quickAdd.query,
            className = uiState.name,
            isBlocked = uiState.quickAdd.isNewRowBlocked,
            onAddNew = { onCommand(ClassCommand.QuickAddNew) },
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
