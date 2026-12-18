package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Per-layout row dimensions. [weightButtonMinWidth] fits the widest two-decimal badge (`"33.33%"`), so
 * weight badges keep one column width across rows instead of jumping between `"50%"` and `"33.33%"`.
 */
@Immutable
internal data class CriteriaTreeMetrics(
    val nameMinWidth: Dp,
    val weightButtonMinWidth: Dp,
    val deleteButtonWidth: Dp,
    val horizontalGap: Dp,
    val subIndent: Dp,
    val addSubIndent: Dp,
) {
    companion object {
        fun forLayout(layout: CriteriaTreeLayout): CriteriaTreeMetrics = when (layout) {
            CriteriaTreeLayout.Phone -> CriteriaTreeMetrics(
                nameMinWidth = 140.dp,
                weightButtonMinWidth = 96.dp,
                deleteButtonWidth = 36.dp,
                horizontalGap = 2.dp,
                subIndent = 24.dp,
                addSubIndent = 20.dp,
            )
            CriteriaTreeLayout.Desktop -> CriteriaTreeMetrics(
                nameMinWidth = 160.dp,
                weightButtonMinWidth = 104.dp,
                deleteButtonWidth = 44.dp,
                horizontalGap = 4.dp,
                subIndent = 36.dp,
                addSubIndent = 28.dp,
            )
        }
    }
}
