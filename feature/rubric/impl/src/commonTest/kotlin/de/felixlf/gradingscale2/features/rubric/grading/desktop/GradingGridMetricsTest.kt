package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class GradingGridMetricsTest {
    @Test
    fun minContentWidth_boardCss() {
        // Board tableMinW = 190 + 148·n: six German levels need 1078 dp, sixteen KMK levels 2558 dp.
        assertEquals(1078.dp, GradingGridMetrics.minContentWidth(6))
        assertEquals(2558.dp, GradingGridMetrics.minContentWidth(16))
        assertEquals(190.dp, GradingGridMetrics.minContentWidth(0))
    }

    @Test
    fun widths_areTheBoardColumns() {
        assertEquals(190.dp, GradingGridMetrics.FIRST_COLUMN_WIDTH)
        assertEquals(148.dp, GradingGridMetrics.MIN_CELL_WIDTH)
    }
}
