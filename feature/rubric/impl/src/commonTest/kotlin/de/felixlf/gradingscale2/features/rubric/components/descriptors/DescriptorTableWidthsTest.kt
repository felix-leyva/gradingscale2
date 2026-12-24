package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class DescriptorTableWidthsTest {
    @Test
    fun cellWidth_sharesWhatTheFirstColumnLeaves_upToSevenLevels() {
        assertEquals(108.dp, DescriptorTableWidths.Wizard.cellWidth(tableWidth = 848.dp, levelCount = 6))
        assertEquals(108.dp, DescriptorTableWidths.Editor.cellWidth(tableWidth = 816.dp, levelCount = 6))
        assertEquals(100.dp, DescriptorTableWidths.Wizard.cellWidth(tableWidth = 900.dp, levelCount = 7))
    }

    /** From eight levels on the table scrolls sideways, so its width does not matter. */
    @Test
    fun cellWidth_isFixedFromEightLevels() {
        assertEquals(156.dp, DescriptorTableWidths.Wizard.cellWidth(tableWidth = 300.dp, levelCount = 8))
        assertEquals(150.dp, DescriptorTableWidths.Editor.cellWidth(tableWidth = 300.dp, levelCount = 15))
    }

    @Test
    fun cellWidth_withoutLevels_isTheWholeRest() =
        assertEquals(648.dp, DescriptorTableWidths.Wizard.cellWidth(tableWidth = 848.dp, levelCount = 0))
}
