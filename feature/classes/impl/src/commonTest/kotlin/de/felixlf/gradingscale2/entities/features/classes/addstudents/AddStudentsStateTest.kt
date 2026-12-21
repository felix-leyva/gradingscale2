package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.BOARD_PASTE
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldStudents
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldSummaries
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AddStudentsStateTest {
    private val draft = AddStudentsDraft(isOpen = true, pasteText = BOARD_PASTE, pickedIds = persistentSetOf("sofia", "tim"))

    private fun state(draft: AddStudentsDraft, className: String = "9b") =
        AddStudentsStateBuilder.of(nineB, addWorldStudents(), addWorldSummaries(), className, draft)

    private fun paste(newCount: Int) = PastePreview("", persistentListOf(), newCount, newCount, 0, 0)

    private val emptyPicker = OtherClassesPicker("", persistentListOf(), persistentListOf(), 0, null, 0, null)

    @Test
    fun state_addCount_followsTheVisibleTab() {
        assertEquals(3, state(draft)?.addCount)
        assertEquals(2, state(draft.copy(tab = AddStudentsTab.OtherClasses))?.addCount)
    }

    @Test
    fun state_canAdd_boundaries() {
        assertFalse(AddStudentsState(AddStudentsTab.TypeOrPaste, "9b", 2, paste(0), emptyPicker).canAdd)
        assertTrue(AddStudentsState(AddStudentsTab.TypeOrPaste, "9b", 2, paste(1), emptyPicker).canAdd)
        assertFalse(AddStudentsState(AddStudentsTab.TypeOrPaste, "9b", 2, paste(1), emptyPicker, isAdding = true).canAdd)
    }

    @Test
    fun builder_closedDraft_null_openDraft_carriesClassAndFlags() {
        assertNull(state(draft.copy(isOpen = false)))
        val open = state(draft.copy(isAdding = true, hasFailed = true), className = "9b draft")
        assertEquals("9b draft", open?.className)
        assertEquals(2, open?.memberCount)
        assertEquals(true, open?.isAdding)
        assertEquals(true, open?.hasFailed)
        assertEquals(AddStudentsTab.TypeOrPaste, open?.tab)
    }
}
