package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_found
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTree
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.currentPhoneForm
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditorModelBuilder
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.closeKeyboardOnTap
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import org.jetbrains.compose.resources.stringResource

private val GAP = 16.dp

/**
 * Phone editor (< 840 dp, or a window lower than 480 dp; screens 27, 29, 43, 46): header, one LazyColumn (banner, basics,
 * tree or descriptor card, mode toggle) and the footer, in a Scaffold so the app's single snackbar host sits above the
 * footer. In a low window the footer's buttons can be the last item of the list instead ([isEditorFooterFixed]). Every
 * item adds its own top gap instead of spacedBy, so the descriptor card's slices stay joined. The fixed footer is hidden
 * while the keyboard leaves no room ([KeyboardRoom]).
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
    val form = currentPhoneForm()
    val hasFixedFooter = isEditorFooterFixed(form)
    val room = currentKeyboardRoom()
    val actions: @Composable (Modifier) -> Unit = { actionsModifier ->
        EditRubricActions(
            canUseForEvaluation = canUseForEvaluation,
            evaluationBlocker = uiState.evaluationBlocker,
            isBusy = uiState.isBusy,
            onDuplicate = callbacks.onDuplicate,
            onUseForEvaluation = callbacks.onUseForEvaluation,
            modifier = actionsModifier,
        )
    }
    Column(modifier = modifier.fillMaxSize()) {
        EditingRubricTopBar(uiState = uiState, layout = CriteriaTreeLayout.Phone, onBack = callbacks.onBack) {
            if (showsBody) {
                ShareRubricButton(onShare = callbacks.onShare, enabled = !uiState.isBusy)
                EditorMoreMenu(onDeleteRubric = callbacks.onDeleteRubric, enabled = !uiState.isBusy)
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f).belowEditingTopBar().closeKeyboardOnTap(room),
            bottomBar = {
                if (showsBody && hasFixedFooter && room == KeyboardRoom.Full) {
                    EditRubricFooter(form = form, actions = actions)
                }
            },
            snackbarHost = { AppSnackbarHost(layout = CriteriaTreeLayout.Phone, snackbarHostState = snackbarHostState) },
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
                showsBody -> PhoneEditorBody(
                    uiState,
                    isDescriptorMode,
                    openCriterionId,
                    callbacks,
                    snackbarHostState,
                    treeState,
                    innerPadding,
                    lastItem = actions.takeUnless { hasFixedFooter },
                )
            }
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
    lastItem: (@Composable (Modifier) -> Unit)?,
) {
    val treeCallbacks = remember(callbacks) { callbacks.toTreeCallbacks() }
    val model = remember(uiState.criteria, uiState.levels, uiState.descriptors) {
        DescriptorEditorModelBuilder.build(uiState.criteria, uiState.levels, uiState.descriptors)
    }
    val cardColor = MaterialTheme.rubricColors.raisedCard
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val itemModifier = Modifier.padding(top = GAP)
    // Between the bars, not behind them: rows would show through the header, and a focused field could hide behind the footer.
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = GAP, end = GAP, bottom = GAP),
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
                    hasGrades = uiState.isInUse,
                )
            }
        }
        item(key = "mode-toggle", contentType = "mode-toggle") {
            DescriptorModeToggle(isDescriptorMode, callbacks.onToggleDescriptorMode, modifier = itemModifier)
        }
        if (lastItem != null) {
            item(key = "actions", contentType = "actions") { lastItem(itemModifier) }
        }
    }
}
