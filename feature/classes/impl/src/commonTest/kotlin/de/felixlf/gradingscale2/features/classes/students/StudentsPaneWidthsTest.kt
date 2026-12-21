package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StudentsPaneWidthsTest {
    @Test
    fun narrowerThanBothMinimums_panelGoesBelow() {
        // 840 dp window minus the 80 dp rail, the 260 dp classes list and 48 dp padding.
        assertNull(StudentsPaneWidths.sidePanelWidth(452.dp))
        assertNull(StudentsPaneWidths.sidePanelWidth(553.dp))
    }

    @Test
    fun bothMinimumsFit_sideBySide_tableNeverUnderItsMinimum() {
        val panel = StudentsPaneWidths.sidePanelWidth(554.dp)
        assertEquals(300.dp, panel)
        assertEquals(StudentsPaneWidths.TableMinWidth, 554.dp - StudentsPaneWidths.Gap - panel!!)
    }

    @Test
    fun betweenMinimumsAndBases_tableGivesWayFirst() {
        assertEquals(300.dp, StudentsPaneWidths.sidePanelWidth(700.dp))
        assertEquals(320.dp, StudentsPaneWidths.sidePanelWidth(824.dp))
    }

    @Test
    fun beyondBases_extraSharedTwoToOne() {
        assertEquals(340.dp, StudentsPaneWidths.sidePanelWidth(844.dp))
        // 1280 dp window minus the 260 dp classes list and 48 dp padding.
        assertEquals(380.dp, StudentsPaneWidths.sidePanelWidth(964.dp))
    }
}
