package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class EditRubricDesktopLayoutModeTest {
    @Test
    fun layoutMode_boundary() {
        assertEquals(EditRubricDesktopLayoutMode.Wrapped, EditRubricDesktopLayoutMode.forContentWidth(840.dp))
        assertEquals(EditRubricDesktopLayoutMode.Wrapped, EditRubricDesktopLayoutMode.forContentWidth(1151.dp))
        assertEquals(EditRubricDesktopLayoutMode.TwoPane, EditRubricDesktopLayoutMode.forContentWidth(1152.dp))
        assertEquals(EditRubricDesktopLayoutMode.TwoPane, EditRubricDesktopLayoutMode.forContentWidth(1440.dp))
    }

    @Test
    fun layoutMode_twoPaneMinimumIsPaddingStructureGapAndDescriptorBasis() {
        assertEquals(1152.dp, EditRubricDesktopLayoutMode.TWO_PANE_MIN)
        assertEquals(440.dp, EditRubricDesktopLayoutMode.STRUCTURE_WIDTH)
    }
}
