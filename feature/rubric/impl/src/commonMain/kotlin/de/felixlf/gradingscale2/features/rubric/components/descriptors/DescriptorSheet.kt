package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit

/** Design: the sheet stops 40 dp below the top so the list behind it stays recognisable. */
private val SHEET_TOP_INSET = 40.dp

/**
 * Stateful ModalBottomSheet (skipPartiallyExpanded, containerColor surfaceContainerLow, imePadding) for one leaf.
 * Renders nothing when [criterionId] is not a leaf of [model] any more; the caller then clears its open id.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DescriptorSheet(
    model: DescriptorEditorModel,
    criterionId: String,
    onDescriptorChange: (DescriptorEdit) -> Unit,
    onNextCriterion: (nextCriterionId: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    focusLevelKey: String? = null,
    onFocusRequested: () -> Unit = {},
) {
    val row = model.leafById(criterionId) ?: return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.padding(top = SHEET_TOP_INSET),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    ) {
        DescriptorSheetContent(
            row = row,
            columns = model.columns,
            isGradeMode = model.isGradeMode,
            onTextChange = { levelKey, text -> onDescriptorChange(DescriptorEdit(row.criterionId, levelKey, text)) },
            onNextCriterion = { model.nextLeafId(row.criterionId)?.let(onNextCriterion) },
            onDone = onDismiss,
            modifier = Modifier.imePadding(),
            focusLevelKey = focusLevelKey,
            onFocusRequested = onFocusRequested,
        )
    }
}
