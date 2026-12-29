package de.felixlf.gradingscale2.entities.usecases.rubric

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetRubricsUsingScaleUseCaseTest {
    private val state = FakeRubricStateHolder()
    private val gradedRubricIds = MutableStateFlow(setOf<String>())
    private val none = RubricsUsingScale(withLevelsOfScale = persistentListOf(), withOwnLevels = persistentListOf())

    private fun rubric(id: String, scaleId: String = "scale") =
        Rubric(id, "Rubric $id", gradeScaleId = scaleId, criteria = persistentListOf(Criterion("c-$id", "Content", 1.0)))

    private fun rubricWithOwnLevels(id: String) =
        rubric(id).copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("L1", "All", 0.0))))

    private fun TestScope.rubricsUsing(scaleId: String) = GetRubricsUsingScaleUseCaseImpl(
        rubricRepository = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { backgroundScope }),
        getRubricUsage = { rubricId ->
            gradedRubricIds.map { graded ->
                val gradedCount = if (rubricId in graded) 1 else 0
                RubricUsage(gradedEvaluationCount = gradedCount, gradedStudentCount = gradedCount, totalEvaluationCount = 3)
            }
        },
    )(scaleId)

    private fun store(vararg rubrics: Rubric) {
        state.snapshot.value = FakeRubricSnapshot(rubrics = persistentListOf<Rubric>().addAll(rubrics.toList()))
    }

    @Test
    fun `graded rubrics on the scale are named, apart by their levels`() = runTest {
        store(rubric("other", scaleId = "another"), rubric("ungraded"), rubricWithOwnLevels("own"), rubric("b"), rubric("a"))
        gradedRubricIds.value = setOf("other", "own", "b", "a")

        rubricsUsing("scale").test {
            val named = awaitItem()
            assertEquals(setOf("Rubric a", "Rubric b"), named.withLevelsOfScale.toSet())
            assertEquals(listOf("Rubric own"), named.withOwnLevels.toList())

            gradedRubricIds.value = setOf("other", "ungraded")
            // Each rubric reports its usage on its own.
            val expected = RubricsUsingScale(persistentListOf("Rubric ungraded"), persistentListOf())
            var latest = awaitItem()
            while (latest != expected) latest = awaitItem()
        }
    }

    @Test
    fun `no rubric on the scale is an answer too`() = runTest {
        assertEquals(none, rubricsUsing("scale").first())
        store(rubric("other", scaleId = "another"))
        gradedRubricIds.value = setOf("other")
        assertEquals(none, rubricsUsing("scale").first())
    }
}
