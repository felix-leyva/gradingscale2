package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget

private val DIALOG_WIDTH = 440.dp

/** Desktop confirmation (screen 49: 440 dp, 28 dp corners); Esc and an outside click mean "Cancel". */
@Composable
internal fun DeleteCriterionDialog(
    target: CriterionDeleteTarget,
    impact: CriterionGradeCount,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = modifier.widthIn(max = DIALOG_WIDTH),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            DeleteCriterionContent(
                title = deleteCriterionTitle(target),
                body = deleteCriterionBody(target, impact),
                layout = CriteriaTreeLayout.Desktop,
                onCancel = onCancel,
                onConfirm = onConfirm,
            )
        }
    }
}
