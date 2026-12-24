package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import kotlinx.collections.immutable.ImmutableList

/**
 * Reusable descriptor editor for the wizard Descriptors step (#18) and the Edit rubric screen (#20).
 * Owns only view state: phone `openCriterionId` (rememberSaveable) and `focusedCriterionId` (remember). Every keystroke
 * goes out through [onDescriptorChange].
 *
 * Host contract:
 * - Keep [isEditing] (desktop; ignored in AlwaysEdit) above any switch that composes this editor in another place, or a
 *   window change ends editing.
 * - Pass [descriptors] from a draft the host updates **synchronously** in its onDescriptorChange handler
 *   (DescriptorEdits.applyTo). Do not wire them straight from the GetRubricUseCase/DB flow: a delayed DB emission
 *   would echo an older text into the field while the user keeps typing. Persist asynchronously.
 * - Place it in a bounded-height slot and never inside another verticalScroll: the phone list is a LazyColumn and
 *   DescriptorTable applies its own verticalScroll; the host only bounds the height.
 * The open sheet closes if its criterion disappears from [criteria].
 *
 * [focusRequest] = a cell the host wants focused once (wizard "Fill in"). Phone: opens that criterion's sheet and
 * focuses the level's field; desktop: switches to editing, brings the cell into view in both scroll directions and
 * focuses it. [onFocusRequestHandled] is called after focusing, so the host clears its one-shot request; an unknown cell
 * (criterion or level gone) requests no focus but still reports handled, so the host's request can never stick.
 * [layout] comes from [descriptorLayout]: a desktop screen can also be too narrow for the table.
 * [widths] lets the wizard pass DescriptorTableWidths.Wizard.
 */
@Composable
internal fun DescriptorEditor(
    criteria: ImmutableList<Criterion>,
    levels: ImmutableList<RubricLevel>,
    descriptors: ImmutableList<Descriptor>,
    isEditing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onDescriptorChange: (DescriptorEdit) -> Unit,
    modifier: Modifier = Modifier,
    tableMode: DescriptorTableMode = DescriptorTableMode.EditorToggle,
    layout: CriteriaTreeLayout = currentCriteriaTreeLayout(),
    widths: DescriptorTableWidths = DescriptorTableWidths.Editor,
    focusRequest: DescriptorCell? = null,
    onFocusRequestHandled: () -> Unit = {},
) {
    val model = remember(criteria, levels, descriptors) { DescriptorEditorModelBuilder.build(criteria, levels, descriptors) }
    val latestOnEditingChange by rememberUpdatedState(onEditingChange)
    val latestOnFocusRequestHandled by rememberUpdatedState(onFocusRequestHandled)
    val validFocusRequest = focusRequest?.takeIf(model::containsCell)
    // Hoisted above the layout switch so resizing between phone and desktop keeps the view state.
    var openCriterionId by rememberSaveable { mutableStateOf<String?>(null) }
    var focusedCriterionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(model) {
        if (openCriterionId?.let(model::leafById) == null) openCriterionId = null
    }
    LaunchedEffect(focusRequest, model) {
        val requested = focusRequest ?: return@LaunchedEffect
        when {
            !model.containsCell(requested) -> latestOnFocusRequestHandled()
            layout == CriteriaTreeLayout.Phone -> openCriterionId = requested.criterionId
            else -> latestOnEditingChange(true)
        }
    }

    when (layout) {
        CriteriaTreeLayout.Phone -> {
            DescriptorList(
                model = model,
                openCriterionId = openCriterionId,
                onLeafClick = { openCriterionId = it },
                modifier = modifier,
            )
            openCriterionId?.let { criterionId ->
                DescriptorSheet(
                    model = model,
                    criterionId = criterionId,
                    onDescriptorChange = onDescriptorChange,
                    onNextCriterion = { openCriterionId = it },
                    onDismiss = { openCriterionId = null },
                    focusLevelKey = validFocusRequest?.takeIf { it.criterionId == criterionId }?.levelKey,
                    onFocusRequested = onFocusRequestHandled,
                )
            }
        }
        CriteriaTreeLayout.Desktop -> DescriptorTable(
            model = model,
            mode = tableMode,
            isEditing = isEditing,
            focusedCriterionId = focusedCriterionId,
            onEditingChange = onEditingChange,
            onTextChange = onDescriptorChange,
            onRowFocusChange = { criterionId, hasFocus ->
                if (hasFocus) {
                    focusedCriterionId = criterionId
                } else if (focusedCriterionId == criterionId) {
                    focusedCriterionId = null
                }
            },
            modifier = modifier,
            widths = widths,
            focusCell = validFocusRequest,
            onFocusRequested = onFocusRequestHandled,
        )
    }
}
