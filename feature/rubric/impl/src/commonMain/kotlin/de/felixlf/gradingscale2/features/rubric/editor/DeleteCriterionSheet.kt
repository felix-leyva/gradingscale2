package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import de.felixlf.gradingscale2.features.rubric.components.RubricModalBottomSheet

/** Phone confirmation (screen 45); dismissing the sheet (scrim, drag, back) means "Cancel". */
@Composable
internal fun DeleteCriterionSheet(
    target: CriterionDeleteTarget,
    impact: CriterionGradeCount,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RubricModalBottomSheet(
        onDismissRequest = onCancel,
        modifier = modifier,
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
