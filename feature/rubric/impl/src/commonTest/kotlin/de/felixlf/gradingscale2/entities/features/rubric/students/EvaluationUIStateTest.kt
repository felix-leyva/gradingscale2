package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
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
        val items = StudentStatusItems.of(evaluation, results(), CalculationStrategies.defaultRounding)
        val loaded = state(items)
        assertEquals(2, loaded.doneCount)
        assertEquals(NextStudent("s3", "Lena Hoffmann"), loaded.nextStudent, "Anna and Jonas are done")
        assertTrue(loaded.isStarted)
        assertFalse(loaded.isUnavailable)
        assertTrue(loaded.canStartGrading)
        assertFalse(loaded.isNameMissing)

        assertFalse(state(items, isBusy = true).canStartGrading)

        val empty = state(persistentListOf())
        assertNull(empty.nextStudent)
        assertTrue(empty.showsGradingButton)
        assertFalse(empty.isStarted)
        assertFalse(empty.canStartGrading)
        assertEquals(0, empty.doneCount)

        assertTrue(state(items, name = "  ").isNameMissing)
    }

    @Test
    fun uiState_unknownStatus_hasNoDoneCount_andNothingToContinue() {
        val unknown = state(StudentStatusItems.of(evaluation, results = null, CalculationStrategies.defaultRounding))
        assertNull(unknown.doneCount)
        assertTrue(unknown.isUnavailable)
        assertNull(unknown.nextStudent)
        assertFalse(unknown.showsGradingButton)
        assertFalse(unknown.canStartGrading)
        assertFalse(unknown.isStarted)
    }

    @Test
    fun uiState_nothingGraded_startsWithTheFirstStudent() {
        val untouched = state(StudentStatusItems.of(evaluation, results(grades = emptyList()), CalculationStrategies.defaultRounding))
        assertFalse(untouched.isStarted)
        assertEquals("s1", untouched.nextStudent?.studentId)
    }

    @Test
    fun uiState_oneGrade_isStarted_andContinuesWithThatStudent() {
        val grades = listOf(EvaluationTestFixtures.grade("s1", "speaking", 0.9))
        val started = state(StudentStatusItems.of(evaluation, results(grades = grades), CalculationStrategies.defaultRounding))
        assertTrue(started.isStarted)
        assertEquals("s1", started.nextStudent?.studentId)
    }

    @Test
    fun uiState_allDone_hasNoButton() {
        val allDone = state(StudentStatusItems.of(evaluation, results(), CalculationStrategies.defaultRounding).filter { it.isDone })
        assertTrue(allDone.isStarted)
        assertNull(allDone.nextStudent)
        assertFalse(allDone.showsGradingButton)
        assertFalse(allDone.canStartGrading)
    }

    @Test
    fun uiState_resultsAreExported_whenThereAreStudentsAndTheirResultsAreKnown() {
        val items = StudentStatusItems.of(evaluation, results(), CalculationStrategies.defaultRounding)
        assertTrue(state(items).canExport)
        assertTrue(
            state(StudentStatusItems.of(evaluation, results(grades = emptyList()), CalculationStrategies.defaultRounding)).canExport,
            "an empty table is a class list",
        )
        assertFalse(state(persistentListOf()).canExport)
        assertFalse(state(items.dropLast(1) + items.last().copy(status = null)).canExport)
        assertFalse(EvaluationUIState(isLoading = true).canExport)
    }
}
