package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EvaluationListUIStateTest {

    @Test
    fun canCreate_onlyOnceLoadedAndNotCreating() {
        assertTrue(EvaluationListUIState(isLoading = false).canCreate)
        assertFalse(EvaluationListUIState.Loading.canCreate, "after a restore the chosen class may be gone")
        assertFalse(EvaluationListUIState(isLoading = false, isCreating = true).canCreate)
    }

    @Test
    fun isNewClassEnabled_unlessCreating() {
        val states = listOf(false, true).map { EvaluationListUIState(isLoading = it) }
        assertEquals(listOf(true, true), states.map { it.isNewClassEnabled }, "a class can be made while the list loads")
        assertEquals(listOf(false, false), states.map { it.copy(isCreating = true).isNewClassEnabled })
    }
}
