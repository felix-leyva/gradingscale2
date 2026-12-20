package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_found
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTree
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.TreeOverlaySnackbarHost
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditorModelBuilder
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val GAP = 16.dp

/**
 * Phone editor (< 840 dp; screens 27, 29, 43, 46): header, one LazyColumn (banner, basics, tree or descriptor card,
 * mode toggle) and the footer, in a Scaffold so the app's single snackbar host sits above the footer. Every item adds
 * its own top gap instead of spacedBy, so the descriptor card's slices stay joined.
 */
@Composable
internal fun PhoneEditRubricLayout(
    uiState: EditRubricUIState,
    isDescriptorMode: Boolean,
    openCriterionId: String?,
    canUseForEvaluation: Boolean,
    callbacks: EditRubricCallbacks,
    snackbarHostState: SnackbarHostState,
    treeState: CriteriaTreeState,
    modifier: Modifier = Modifier,
) {
    val showsBody = !uiState.isLoading && !uiState.isMissing
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { EditRubricPhoneHeader(saveStatus = uiState.saveStatus.takeIf { showsBody }, onBack = callbacks.onBack) },
        bottomBar = {
            if (showsBody) {
                EditRubricFooter(canUseForEvaluation, uiState.isBusy, callbacks.onDuplicate, callbacks.onUseForEvaluation)
            }
        },
        snackbarHost = { TreeOverlaySnackbarHost(layout = CriteriaTreeLayout.Phone, snackbarHostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        when {
            uiState.isMissing -> Text(
                text = stringResource(Res.string.rubric_editor_not_found),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(innerPadding).padding(GAP),
            )
            showsBody -> PhoneEditorBody(uiState, isDescriptorMode, openCriterionId, callbacks, snackbarHostState, treeState, innerPadding)
        }
    }
}

@Composable
private fun PhoneEditorBody(
    uiState: EditRubricUIState,
    isDescriptorMode: Boolean,
    openCriterionId: String?,
    callbacks: EditRubricCallbacks,
    snackbarHostState: SnackbarHostState,
    treeState: CriteriaTreeState,
    innerPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    val treeCallbacks = remember(callbacks) { callbacks.toTreeCallbacks() }
    val model = remember(uiState.criteria, uiState.levels, uiState.descriptors) {
        DescriptorEditorModelBuilder.build(uiState.criteria, uiState.levels, uiState.descriptors)
    }
    val cardColor = MaterialTheme.rubricColors.raisedCard
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val itemModifier = Modifier.padding(top = GAP)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection) + GAP,
            end = innerPadding.calculateEndPadding(layoutDirection) + GAP,
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() + GAP,
        ),
    ) {
        uiState.usage?.takeIf { uiState.isInUse }?.let { usage ->
            item(key = "banner", contentType = "banner") { InUseBanner(usage = usage, modifier = itemModifier) }
        }
        item(key = "basics", contentType = "basics") {
            EditRubricBasics(uiState, showsMenu = false, isScalePickerOpen = false, callbacks = callbacks, modifier = itemModifier)
        }
        if (isDescriptorMode) {
            item(key = "descriptor-gap", contentType = "gap") { Spacer(itemModifier) }
            phoneDescriptorCard(model, uiState.isGradeMode, openCriterionId, cardColor, borderColor, callbacks.onOpenDescriptors)
        } else {
            item(key = "tree", contentType = "tree") {
                CriteriaTree(
                    criteria = uiState.criteria,
                    callbacks = treeCallbacks,
                    modifier = itemModifier,
                    state = treeState,
                    layout = CriteriaTreeLayout.Phone,
                    snackbarHostState = snackbarHostState,
                )
            }
        }
        item(key = "mode-toggle", contentType = "mode-toggle") {
            DescriptorModeToggle(isDescriptorMode, callbacks.onToggleDescriptorMode, modifier = itemModifier)
        }
    }
}
