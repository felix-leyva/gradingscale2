package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradingGridCellTest {
    private fun cell(isSelected: Boolean, entered: String? = null) = GradingGridCell(
        criterionId = "conj",
        levelKey = "de-3",
        text = "Regular forms correct, irregular often wrong",
        isFallback = false,
        isGradeLevel = true,
        isSelected = isSelected,
        enteredPercentText = entered,
    )

    @Test
    fun chooseCommand_selectedCellDoesNothing() {
        assertNull(cell(isSelected = true).chooseCommand)
        // An exact value stays: clicking its selected cell must not replace it with the level.
        assertNull(cell(isSelected = true, entered = "72.5").chooseCommand)
    }

    @Test
    fun chooseCommand_unselectedCell_choosesItsLeafAndLevel() {
        assertEquals(GradeStudentCommand.ChooseLevel(criterionId = "conj", levelKey = "de-3"), cell(isSelected = false).chooseCommand)
    }

    @Test
    fun key_isLeafAndLevel() {
        assertEquals("conj/de-3", cell(isSelected = false).key)
    }
}
