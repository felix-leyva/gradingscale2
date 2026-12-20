package de.felixlf.gradingscale2.entities.features.rubric.editor

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.count
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeleteImpactsSourceTest {
    private val calls = mutableListOf<List<String>>()

    /** Count = number of leaf ids asked, so the map shows which ids each criterion was counted with. */
    private val countUseCase = GetCriteriaGradeCountUseCase { ids ->
        calls += ids
        flowOf(CriterionGradeCount(gradeCount = ids.size, studentCount = 1, evaluationCount = 1))
    }

    @Test
    fun impacts_notInUse_emptyWithoutCounting() = runTest {
        DeleteImpactsSource.observe(flowOf(storedRubric()), flowOf(notInUse), countUseCase).test {
            assertEquals(persistentMapOf(), awaitItem())
            awaitComplete()
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun impacts_inUse_oneEntryPerStoredCriterion() = runTest {
        DeleteImpactsSource.observe(flowOf(storedRubric()), flowOf(inUse), countUseCase).test {
            val map = awaitItem()
            assertEquals(
                mapOf(
                    "vocab" to count(grades = 2, students = 1),
                    "range" to count(grades = 1, students = 1),
                    "choice" to count(grades = 1, students = 1),
                    "grammar" to count(grades = 3, students = 1),
                    "accents" to count(grades = 1, students = 1),
                    "conj" to count(grades = 1, students = 1),
                    "structure" to count(grades = 1, students = 1),
                    "exec" to count(grades = 1, students = 1),
                ),
                map,
            )
            awaitComplete()
        }
        assertTrue(listOf("accents", "conj", "structure") in calls)
        assertTrue(listOf("exec") in calls)
        assertTrue(listOf("range", "choice") in calls)
    }

    @Test
    fun impacts_emptyCriteria_emitEmptyMap() = runTest {
        DeleteImpactsSource.observe(flowOf(storedRubric(criteria = persistentListOf())), flowOf(inUse), countUseCase).test {
            assertEquals(persistentMapOf(), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun impacts_removedCriterionDisappears_sameStructureCountsNothingNew() = runTest {
        val stored = MutableStateFlow<Rubric?>(storedRubric())
        DeleteImpactsSource.observe(stored, MutableStateFlow<RubricUsage>(inUse), countUseCase).test {
            assertTrue("grammar" in awaitItem())
            val callsBefore = calls.size
            stored.value = storedRubric(name = "Renamed")
            expectNoEvents()
            assertEquals(callsBefore, calls.size)
            stored.value = storedRubric(criteria = withoutGrammar)
            val after = awaitItem()
            assertTrue("grammar" !in after && "accents" !in after)
            assertTrue("vocab" in after)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
