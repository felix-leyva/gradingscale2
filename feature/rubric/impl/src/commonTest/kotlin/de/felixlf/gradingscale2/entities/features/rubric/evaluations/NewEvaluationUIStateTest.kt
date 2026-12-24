package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewEvaluationUIStateTest {
    private val fixed = NewEvaluationUIState(isLoading = false, fixedRubric = EvaluationRubricOption("r1", "Oral exam"))
    private val free = NewEvaluationUIState(
        isLoading = false,
        isRubricFixed = false,
        rubricOptions = persistentListOf(EvaluationRubricOption("r2", "Essay"), EvaluationRubricOption("r1", "Oral exam")),
    )

    @Test
    fun canCreate_onlyOnceLoadedAndNotCreating() {
        assertTrue(fixed.canCreate(chosenRubricId = null, classId = "9b"))
        assertFalse(fixed.canCreate(chosenRubricId = null, classId = null), "no class")
        assertFalse(fixed.copy(isCreating = true).canCreate(chosenRubricId = null, classId = "9b"))
        assertFalse(fixed.copy(isLoading = true).canCreate(chosenRubricId = null, classId = "9b"), "the restored class may be gone")
        assertFalse(NewEvaluationUIState.Loading.canCreate(chosenRubricId = "r1", classId = "9b"))
    }

    @Test
    fun canCreate_needsARubric() {
        assertTrue(free.canCreate(chosenRubricId = "r1", classId = "9b"))
        assertFalse(free.canCreate(chosenRubricId = null, classId = "9b"), "no rubric chosen")
        assertFalse(free.canCreate(chosenRubricId = "r3", classId = "9b"), "the chosen rubric was deleted")
        assertFalse(free.canCreate(chosenRubricId = "r1", classId = null))
        assertFalse(fixed.copy(fixedRubric = null).canCreate(chosenRubricId = "r1", classId = "9b"), "the given rubric was deleted")
    }

    @Test
    fun isNewClassEnabled_unlessCreating() {
        val states = listOf(false, true).map { NewEvaluationUIState(isLoading = it) }
        assertEquals(listOf(true, true), states.map { it.isNewClassEnabled }, "a class can be made while the form loads")
        assertEquals(listOf(false, false), states.map { it.copy(isCreating = true).isNewClassEnabled })
    }
}
