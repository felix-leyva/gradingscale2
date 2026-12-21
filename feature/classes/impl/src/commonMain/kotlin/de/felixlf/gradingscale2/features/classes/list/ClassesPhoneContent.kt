package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_empty
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class
import de.felixlf.gradingscale2.core.ui.resources.classes_title
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.FooterActionButton
import de.felixlf.gradingscale2.features.classes.components.SerifTitle
import de.felixlf.gradingscale2.theme.AppTheme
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
        topBar = { ClassesPhoneHeader() },
        bottomBar = { FooterActionButton(text = stringResource(Res.string.classes_new_class), onClick = onNewClass) },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        if (!uiState.isLoading) {
            ClassesList(uiState, isArchivedExpanded, onOpenClass, onOpenAllStudents, onToggleArchived, listPadding(innerPadding))
        }
    }
}

@Composable
private fun ClassesList(
    uiState: ClassesUIState,
    isArchivedExpanded: Boolean,
    onOpenClass: (classId: String) -> Unit,
    onOpenAllStudents: () -> Unit,
    onToggleArchived: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (uiState.hasNoClasses) {
            item(key = "empty", contentType = "empty") {
                Text(
                    text = stringResource(Res.string.classes_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
        items(uiState.activeClasses, key = { it.classId }, contentType = { "class" }) { item ->
            ClassCard(item = item, onClick = { onOpenClass(item.classId) })
        }
        item(key = "all", contentType = "all") {
            AllStudentsCard(uiState.studentCount, uiState.activeClassCount, onOpenAllStudents, Modifier.padding(top = 8.dp))
        }
        if (uiState.hasArchived) {
            item(key = "archived-toggle", contentType = "archived-toggle") {
                ArchivedToggle(count = uiState.archivedCount, isExpanded = isArchivedExpanded, onToggle = onToggleArchived)
            }
        }
        if (isArchivedExpanded) {
            items(uiState.archivedClasses, key = { "archived-" + it.classId }, contentType = { "archived-class" }) { item ->
                ClassCard(item = item, onClick = { onOpenClass(item.classId) })
            }
        }
    }
}

@Composable
private fun listPadding(innerPadding: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
        top = innerPadding.calculateTopPadding() + 16.dp,
        end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
        bottom = innerPadding.calculateBottomPadding() + 16.dp,
    )
}

/** "Classes" in serif 22/28, min 64 dp, outlineVariant divider below. */
@Composable
private fun ClassesPhoneHeader() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SerifTitle(text = stringResource(Res.string.classes_title))
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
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
