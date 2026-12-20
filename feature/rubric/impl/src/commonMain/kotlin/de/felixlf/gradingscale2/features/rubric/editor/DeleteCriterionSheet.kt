package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget

/** Phone confirmation (screen 45); dismissing the sheet (scrim, drag, back) means "Cancel". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteCriterionSheet(
    target: CriterionDeleteTarget,
    impact: CriterionGradeCount,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onCancel,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    ) {
        DeleteCriterionContent(
            title = deleteCriterionTitle(target),
            body = deleteCriterionBody(target, impact),
            layout = CriteriaTreeLayout.Phone,
            onCancel = onCancel,
            onConfirm = onConfirm,
        )
    }
}
