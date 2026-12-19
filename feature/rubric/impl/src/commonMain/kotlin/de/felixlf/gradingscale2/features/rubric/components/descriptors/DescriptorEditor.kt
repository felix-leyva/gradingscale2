package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import kotlinx.collections.immutable.ImmutableList

/**
 * Reusable descriptor editor for the wizard Descriptors step (#18) and the Edit rubric screen (#20).
 * Owns only view state: phone `openCriterionId` (rememberSaveable), desktop `isEditing` (rememberSaveable; ignored in
 * AlwaysEdit) and `focusedCriterionId` (remember). Every keystroke goes out through [onDescriptorChange].
 *
 * Host contract:
 * - Pass [descriptors] from a draft the host updates **synchronously** in its onDescriptorChange handler
 *   (DescriptorEdits.applyTo). Do not wire them straight from the GetRubricUseCase/DB flow: a delayed DB emission
 *   would echo an older text into the field while the user keeps typing. Persist asynchronously.
 * - Place it in a bounded-height slot and never inside another verticalScroll: the phone list is a LazyColumn and
 *   DescriptorTable applies its own verticalScroll; the host only bounds the height.
 * The open sheet closes if its criterion disappears from [criteria].
 */
@Composable
internal fun DescriptorEditor(
    criteria: ImmutableList<Criterion>,
    levels: ImmutableList<RubricLevel>,
    descriptors: ImmutableList<Descriptor>,
    onDescriptorChange: (DescriptorEdit) -> Unit,
    modifier: Modifier = Modifier,
    tableMode: DescriptorTableMode = DescriptorTableMode.EditorToggle,
    layout: CriteriaTreeLayout = currentCriteriaTreeLayout(),
) {
    val model = remember(criteria, levels, descriptors) { DescriptorEditorModelBuilder.build(criteria, levels, descriptors) }
    // Hoisted above the layout switch so resizing between phone and desktop keeps the view state.
    var openCriterionId by rememberSaveable { mutableStateOf<String?>(null) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var focusedCriterionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(model) {
        if (openCriterionId?.let(model::leafById) == null) openCriterionId = null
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
                )
            }
        }
        CriteriaTreeLayout.Desktop -> DescriptorTable(
            model = model,
            mode = tableMode,
            isEditing = isEditing,
            focusedCriterionId = focusedCriterionId,
            onEditingChange = { isEditing = it },
            onTextChange = onDescriptorChange,
            onRowFocusChange = { criterionId, hasFocus ->
                if (hasFocus) {
                    focusedCriterionId = criterionId
                } else if (focusedCriterionId == criterionId) {
                    focusedCriterionId = null
                }
            },
            modifier = modifier,
        )
    }
}
