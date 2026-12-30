package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_empty
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class
import de.felixlf.gradingscale2.core.ui.resources.classes_title
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.classes.list.ClassCardItem
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.FooterActionButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Phone Classes list (board 50): serif header, class cards, All students, the collapsible archived classes and the
 * "New class" footer. [snackbarHost] is filled only by ClassesScreen (one host per visible screen).
 */
@Composable
internal fun ClassesPhoneContent(
    uiState: ClassesUIState,
    isArchivedExpanded: Boolean,
    onOpenClass: (classId: String) -> Unit,
    onOpenAllStudents: () -> Unit,
    onToggleArchived: () -> Unit,
    onNewClass: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            ListTopBar(title = stringResource(Res.string.classes_title), layout = AdaptiveLayout.Phone) {
                if (!uiState.isLoading) CoachMarkHelpButton(CoachMarkScreen.Classes)
            }
        },
        bottomBar = {
            FooterActionButton(
                text = stringResource(Res.string.classes_new_class),
                onClick = onNewClass,
                buttonModifier = Modifier.coachMarkAnchor(CoachMarkTarget.NewClass, isReady = !uiState.isLoading),
            )
        },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        if (!uiState.isLoading) {
            ClassesList(uiState, isArchivedExpanded, onOpenClass, onOpenAllStudents, onToggleArchived, Modifier.padding(innerPadding))
        }
    }
}

/**
 * Not lazy, as the list is short: the help mark of "All students" needs the card also while it is scrolled away below the
 * classes. Between the bars, not behind them: rows would show through the header.
 */
@Composable
private fun ClassesList(
    uiState: ClassesUIState,
    isArchivedExpanded: Boolean,
    onOpenClass: (classId: String) -> Unit,
    onOpenAllStudents: () -> Unit,
    onToggleArchived: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (uiState.hasNoClasses) {
            Text(
                text = stringResource(Res.string.classes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
        ClassCards(uiState.activeClasses, onOpenClass)
        AllStudentsCard(
            studentCount = uiState.studentCount,
            activeClassCount = uiState.activeClassCount,
            onClick = onOpenAllStudents,
            modifier = Modifier.padding(top = 8.dp).coachMarkAnchor(CoachMarkTarget.AllStudents),
        )
        if (uiState.hasArchived) {
            ArchivedToggle(count = uiState.archivedCount, isExpanded = isArchivedExpanded, onToggle = onToggleArchived)
        }
        if (isArchivedExpanded) ClassCards(uiState.archivedClasses, onOpenClass)
    }
}

@Composable
private fun ClassCards(classes: ImmutableList<ClassCardItem>, onOpenClass: (classId: String) -> Unit) = classes.forEach { item ->
    key(item.classId) { ClassCard(item = item, onClick = { onOpenClass(item.classId) }) }
}

@Composable
private fun ClassesPhoneContentPreview(
    darkTheme: Boolean,
    uiState: ClassesUIState = ClassesPreviewData.classes,
    expanded: Boolean = false,
) =
    AppTheme(darkTheme = darkTheme) {
        ClassesPhoneContent(
            uiState = uiState,
            isArchivedExpanded = expanded,
            onOpenClass = {},
            onOpenAllStudents = {},
            onToggleArchived = {},
            onNewClass = {},
        )
    }

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassesPhoneContentLightPreview() = ClassesPhoneContentPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassesPhoneContentDarkPreview() = ClassesPhoneContentPreview(darkTheme = true, expanded = true)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun ClassesPhoneContentHugeFontPreview() = ClassesPhoneContentPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassesPhoneContentEmptyPreview() = ClassesPhoneContentPreview(darkTheme = false, uiState = ClassesPreviewData.noClasses)
