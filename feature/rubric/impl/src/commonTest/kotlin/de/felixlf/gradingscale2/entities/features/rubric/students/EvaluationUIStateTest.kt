package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluationUIStateTest {

    private fun state(students: List<StudentStatusItem>, isBusy: Boolean = false, name: String = "Spanish oral exam") =
        EvaluationUIState(isLoading = false, name = name, students = students.toPersistentList(), isBusy = isBusy)

    @Test
    fun uiState_derivations() {
        val items = StudentStatusItems.of(evaluation, results())
        val loaded = state(items)
        assertEquals(2, loaded.doneCount)
        assertEquals("s1", loaded.firstStudentId)
        assertTrue(loaded.canStartGrading)
        assertFalse(loaded.isNameMissing)

        assertFalse(state(items, isBusy = true).canStartGrading)

        val empty = state(persistentListOf())
        assertNull(empty.firstStudentId)
        assertFalse(empty.canStartGrading)
        assertEquals(0, empty.doneCount)

        assertTrue(state(items, name = "  ").isNameMissing)
    }

    @Test
    fun uiState_unknownStatus_hasNoDoneCount() {
        val unknown = state(StudentStatusItems.of(evaluation, results = null))
        assertNull(unknown.doneCount)
        assertTrue(unknown.canStartGrading)
    }
}
