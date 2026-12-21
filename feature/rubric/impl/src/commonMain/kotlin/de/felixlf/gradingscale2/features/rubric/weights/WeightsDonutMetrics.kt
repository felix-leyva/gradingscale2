package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout

/** Size table of the donut per layout; the centre readout's limits come from the hole the ring leaves. */
internal data class WeightsDonutMetrics(
    val donutSize: Dp,
    val baseStrokeWidth: Dp,
    val focusedStrokeWidth: Dp,
    val handleRadius: Dp,
    val handleStrokeWidth: Dp,
    val centerReadoutMaxWidth: Dp,
    val percentFontSize: TextUnit,
    val percentLineHeight: TextUnit,
    val showTotalLabel: Boolean,
)

/** Phone donut 200 dp, desktop 240 dp (board sizes); the desktop readout also shows "Total 100%". */
internal fun donutMetricsFor(layout: CriteriaTreeLayout): WeightsDonutMetrics = when (layout) {
    CriteriaTreeLayout.Phone -> WeightsDonutMetrics(
        donutSize = 200.dp,
        baseStrokeWidth = 33.dp,
        focusedStrokeWidth = 40.dp,
        handleRadius = 11.dp,
        handleStrokeWidth = 2.5.dp,
        centerReadoutMaxWidth = 100.dp,
        percentFontSize = 32.sp,
        percentLineHeight = 40.sp,
        showTotalLabel = false,
    )
    CriteriaTreeLayout.Desktop -> WeightsDonutMetrics(
        donutSize = 240.dp,
        baseStrokeWidth = 40.dp,
        focusedStrokeWidth = 48.dp,
        handleRadius = 11.dp,
        handleStrokeWidth = 3.dp,
        centerReadoutMaxWidth = 120.dp,
        percentFontSize = 36.sp,
        percentLineHeight = 44.sp,
        showTotalLabel = true,
    )
}
