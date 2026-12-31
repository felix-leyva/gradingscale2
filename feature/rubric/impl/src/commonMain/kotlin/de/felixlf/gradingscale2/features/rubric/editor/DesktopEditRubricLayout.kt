package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_found
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTree
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditor
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableMode
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableWidths
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorsIntro
import de.felixlf.gradingscale2.features.rubric.components.descriptors.descriptorLayout
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricDesktopLayoutMode.Companion.GAP
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricDesktopLayoutMode.Companion.PADDING
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricDesktopLayoutMode.Companion.STRUCTURE_WIDTH
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop editor (≥ 840 dp, but never in a window lower than 480 dp; screens 7, 10, 47): header with the actions, the
 * in-use banner across the full width, the 440 dp structure pane (basics + tree) and #17's descriptor editor. [mode]
 * TwoPane puts them side by side; Wrapped (840–1151 dp) stacks them in one LazyColumn, the descriptor pane bounded to the
 * viewport (it scrolls itself). The app's single snackbar host sits bottom-start with a 24 dp inset.
 */
@Composable
internal fun DesktopEditRubricLayout(
    uiState: EditRubricUIState,
    mode: EditRubricDesktopLayoutMode,
    isEditingDescriptors: Boolean,
    isScalePickerOpen: Boolean,
    canUseForEvaluation: Boolean,
    callbacks: EditRubricCallbacks,
    snackbarHostState: SnackbarHostState,
    treeState: CriteriaTreeState,
    modifier: Modifier = Modifier,
) {
    val showsBody = !uiState.isLoading && !uiState.isMissing
    // A Surface (not Box.background) so content colour, e.g. the back arrow, follows the theme in dark mode.
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            EditRubricDesktopHeader(
                uiState = uiState,
                canUseForEvaluation = canUseForEvaluation,
                onBack = callbacks.onBack,
                onDuplicate = callbacks.onDuplicate,
                onUseForEvaluation = callbacks.onUseForEvaluation,
                onShare = callbacks.onShare,
                onDeleteRubric = callbacks.onDeleteRubric,
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth().belowEditingTopBar()) {
                val structure: @Composable (Modifier) -> Unit = { paneModifier ->
                    StructurePane(uiState, isScalePickerOpen, callbacks, snackbarHostState, treeState, paneModifier)
                }
                val descriptors: @Composable (Modifier) -> Unit = { paneModifier ->
                    DescriptorPane(uiState, mode, isEditingDescriptors, callbacks, paneModifier)
                }
                when {
                    uiState.isMissing -> Text(
                        text = stringResource(Res.string.rubric_editor_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(PADDING),
                    )
                    !showsBody -> Unit
                    mode == EditRubricDesktopLayoutMode.TwoPane -> Column(
                        modifier = Modifier.fillMaxSize().padding(PADDING),
                        verticalArrangement = Arrangement.spacedBy(GAP),
                    ) {
                        uiState.usage?.takeIf { uiState.isInUse }?.let { InUseBanner(usage = it) }
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                            structure(Modifier.width(STRUCTURE_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState()))
                            descriptors(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(PADDING),
                        verticalArrangement = Arrangement.spacedBy(GAP),
                    ) {
                        uiState.usage?.takeIf { uiState.isInUse }?.let { usage ->
                            item(key = "banner", contentType = "banner") { InUseBanner(usage = usage) }
                        }
                        item(key = "structure", contentType = "structure") { structure(Modifier.width(STRUCTURE_WIDTH)) }
                        item(key = "descriptors", contentType = "descriptors") { descriptors(Modifier.fillParentMaxHeight()) }
                    }
                }
                AppSnackbarHost(
                    layout = CriteriaTreeLayout.Desktop,
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomStart).padding(PADDING - 16.dp),
                )
            }
        }
    }
}

@Composable
private fun StructurePane(
    uiState: EditRubricUIState,
    isScalePickerOpen: Boolean,
    callbacks: EditRubricCallbacks,
    snackbarHostState: SnackbarHostState,
    treeState: CriteriaTreeState,
    modifier: Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        EditRubricBasics(uiState = uiState, showsMenu = true, isScalePickerOpen = isScalePickerOpen, callbacks = callbacks)
        CriteriaTree(
            criteria = uiState.criteria,
            callbacks = remember(callbacks) { callbacks.toTreeCallbacks() },
            state = treeState,
            layout = CriteriaTreeLayout.Desktop,
            snackbarHostState = snackbarHostState,
            hasGrades = uiState.isInUse,
        )
    }
}

@Composable
private fun DescriptorPane(
    uiState: EditRubricUIState,
    mode: EditRubricDesktopLayoutMode,
    isEditing: Boolean,
    callbacks: EditRubricCallbacks,
    modifier: Modifier,
) {
    val widths = DescriptorTableWidths.Editor
    val layout = descriptorLayout(
        screenLayout = CriteriaTreeLayout.Desktop,
        width = mode.descriptorWidth(currentContentWidth()),
        levelCount = uiState.levels.size,
        widths = widths,
    )
    val editor: @Composable (Modifier) -> Unit = { editorModifier ->
        DescriptorEditor(
            criteria = uiState.criteria,
            levels = uiState.levels,
            descriptors = uiState.descriptors,
            isEditing = isEditing,
            onEditingChange = callbacks.onEditingDescriptorsChange,
            onDescriptorChange = { callbacks.onCommand(EditRubricCommand.EditDescriptor(it)) },
            modifier = editorModifier,
            tableMode = DescriptorTableMode.EditorToggle,
            layout = layout,
            widths = widths,
        )
    }
    if (layout == CriteriaTreeLayout.Desktop) {
        editor(modifier)
    } else {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DescriptorsIntro(isTable = false, isDesktop = true, isGradeMode = uiState.isGradeMode)
            editor(Modifier.weight(1f, fill = false))
        }
    }
}
