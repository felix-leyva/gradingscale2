package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EvaluationProgressSourceTest {

    private fun source(results: Map<String, EvaluationResults?>) = GetEvaluationResultsUseCase { id -> flowOf(results[id]) }

    private suspend fun observe(evaluations: ImmutableList<Evaluation>, results: Map<String, EvaluationResults?>) =
        EvaluationProgressSource.observe(flowOf(evaluations), source(results)).first()

    @Test
    fun progress_emptyEvaluationList_emitsEmptyList() = runTest {
        assertTrue(observe(persistentListOf(), emptyMap()).isEmpty())
    }

    @Test
    fun progress_combinesResultsPerEvaluation_inRepositoryOrder() = runTest {
        val unknown = evaluation.copy(id = "e0", name = "Scale deleted", classId = "class-10a", className = "10a")
        val empty = Evaluation(id = "e2", rubricId = "r1", name = "", classId = "class-empty")
        val items = observe(
            persistentListOf(unknown, evaluation, empty),
            mapOf("e0" to null, evaluation.id to results(), "e2" to results(evaluation = empty)),
        )
        assertEquals(
            listOf(
                EvaluationListItem("e0", "Scale deleted", "10a", studentCount = 4, doneCount = null, firstStudentId = "s1"),
                EvaluationListItem("e1", "Spanish oral exam", "9b", studentCount = 4, doneCount = 2, firstStudentId = "s1"),
                EvaluationListItem("e2", "", "", studentCount = 0, doneCount = 0, firstStudentId = null),
            ),
            items,
        )
        assertTrue(items[2].isNameMissing)
    }

    @Test
    fun progress_countsGradedLeavers_hidesUngradedOnes_firstIsTheFirstMemberAtoZ() = runTest {
        val unknown = RosterTestFixtures.evaluation.copy(id = "e0")
        val onlyHidden = RosterTestFixtures.onlyHiddenLeaver.copy(id = "e2")
        val items = observe(
            persistentListOf(unknown, RosterTestFixtures.evaluation, onlyHidden),
            mapOf("e0" to null, "e1" to RosterTestFixtures.results(), "e2" to RosterTestFixtures.results(onlyHidden)),
        )
        assertEquals(listOf(8, 7, 0), items.map { it.studentCount }, "unknown grades: every row counts")
        assertEquals(listOf(null, 2, 0), items.map { it.doneCount })
        assertEquals(listOf(RosterTestFixtures.ANNA, RosterTestFixtures.ANNA, null), items.map { it.firstStudentId })
    }

    @Test
    fun progress_countsOnlyListedStudents_whenResultsLagBehindARemoval() = runTest {
        val shrunk = evaluation.copy(students = evaluation.students.drop(1).toPersistentList())
        val items = observe(persistentListOf(shrunk), mapOf(evaluation.id to results()))
        assertEquals(1, items.single().doneCount)
        assertEquals(3, items.single().studentCount)
        assertEquals("s2", items.single().firstStudentId)
    }
}
