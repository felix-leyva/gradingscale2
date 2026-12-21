package de.felixlf.gradingscale2.entities.usecases.rubric

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.FakeTransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GetEvaluationResultsUseCaseTest {

    private fun germanScale(): GradeScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
            Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
            Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
            Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
        ),
    )

    private fun specSection6Rubric(): Rubric = Rubric(
        id = "r-oral",
        name = "Oral exam, year 9",
        subject = "Spanish",
        gradeScaleId = "de",
        levelMode = LevelMode.OnePerGrade,
        criteria = persistentListOf(
            Criterion(
                id = "vocab",
                name = "Vocabulary",
                weight = 0.3,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 0.6),
                    Criterion(id = "word_choice", name = "Word choice", weight = 0.4),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.4,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 0.25),
                    Criterion(id = "conj", name = "Conjugation", weight = 0.5),
                    Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
                ),
            ),
            Criterion(
                id = "exec",
                name = "Execution",
                weight = 0.3,
            ),
        ),
    )

    private class Harness(scope: TestScope) {
        val state = FakeRubricStateHolder()
        val rubricRepo = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
        val evalRepo = EvaluationRepositoryImpl(FakeEvaluationDao(state), FakeTransitionalEvaluationClassDao(state))
        val gradeRepo = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))
        val gradeScaleRepo = FakeGradeScaleRepository()

        private var seq = 0
        val idGenerator = RubricIdGenerator { "id-${++seq}" }

        val upsertRubric = UpsertRubricUseCaseImpl(rubricRepo, idGenerator)
        val upsertEvaluation = UpsertEvaluationUseCaseImpl(evalRepo, idGenerator)
        val deleteEvaluation = DeleteEvaluationUseCaseImpl(evalRepo)
        val setGrade = SetCriterionGradeUseCaseImpl(gradeRepo)
        val clearGrade = ClearCriterionGradeUseCaseImpl(gradeRepo)
        val getEvaluationResults = GetEvaluationResultsUseCaseImpl(
            evaluationRepository = evalRepo,
            rubricRepository = rubricRepo,
            gradeScaleRepository = gradeScaleRepo,
            criterionGradeRepository = gradeRepo,
        )
    }

    @Test
    fun computes_worked_example_spec_section6_and_recalculates_when_weights_or_criteria_change() = runTest {
        val harness = Harness(this)
        harness.gradeScaleRepo.addGradeScale(germanScale())

        val distractorRubric = Rubric("r-dist", "Distractor", gradeScaleId = "de", criteria = persistentListOf(Criterion("d-1", "D", 1.0)))
        assertTrue(harness.upsertRubric(distractorRubric).isSome())
        val rubric = specSection6Rubric()
        assertTrue(harness.upsertRubric(rubric).isSome())

        val lena = Student("lena", "Lena Hoffmann")
        val jonas = Student("jonas", "Jonas Weber")
        val mia = Student("mia", "Mia Ungraded")
        harness.state.seedClass("class-9a", "9a", Student("d-st", "Other"))
        harness.state.seedClass("class-9b", "9b", lena, jonas, mia)
        val distractorEval = Evaluation("ev-dist", "r-dist", "Other", classId = "class-9a")
        val evaluation = Evaluation(id = "ev-1", rubricId = rubric.id, name = "Spanish oral exam", classId = "class-9b")
        assertTrue(harness.upsertEvaluation(distractorEval).isSome())
        assertTrue(harness.upsertEvaluation(evaluation).isSome())
        assertTrue(harness.setGrade(CriterionGrade("ev-dist", "d-st", "d-1", "de-1")).isSome())

        val lenaGrades = listOf(
            CriterionGrade("ev-1", "lena", "range", "de-1"),
            CriterionGrade("ev-1", "lena", "word_choice", "de-2"),
            CriterionGrade("ev-1", "lena", "accents", "de-2", exactPercent = 0.88),
            CriterionGrade("ev-1", "lena", "conj", "de-4"),
            CriterionGrade("ev-1", "lena", "structure", "de-3", exactPercent = 0.725),
            CriterionGrade("ev-1", "lena", "exec", "de-1"),
        )
        lenaGrades.forEach { assertTrue(harness.setGrade(it).isSome()) }
        assertTrue(harness.setGrade(CriterionGrade("ev-1", "jonas", "exec", "de-2")).isSome())

        harness.getEvaluationResults("ev-1").test {
            val initial = assertNotNull(awaitItem())
            assertNull(initial.resultForStudent("missing"))

            val lenaRes = assertNotNull(initial.resultForStudent("lena"))
            assertTrue(lenaRes.result.isFinal)
            assertClose(0.8405, assertNotNull(lenaRes.result.finalPercentage))
            assertEquals("2", assertNotNull(lenaRes.result.finalGrade).namedGrade)

            val jonasRes = assertNotNull(initial.resultForStudent("jonas"))
            assertTrue(jonasRes.result.isProvisional)
            assertEquals(1, jonasRes.result.gradedLeafCount)
            assertEquals(6, jonasRes.result.totalLeafCount)
            assertClose(0.86, assertNotNull(jonasRes.result.finalPercentage))

            val miaRes = assertNotNull(initial.resultForStudent("mia"))
            assertTrue(miaRes.grades.isEmpty())
            assertNull(miaRes.result.finalPercentage)
            assertFalse(miaRes.result.isProvisional)
            assertFalse(miaRes.result.isFinal)

            // Unrelated distractor change must not re-emit
            assertTrue(harness.setGrade(CriterionGrade("ev-dist", "d-st", "d-1", "de-2")).isSome())
            expectNoEvents()

            // 1. Change weights on rubric -> computed result updates automatically without touching grades
            val reweighted = rubric.copy(
                criteria = persistentListOf(
                    rubric.criteria[0].copy(weight = 0.1),
                    rubric.criteria[1].copy(weight = 0.8),
                    rubric.criteria[2].copy(weight = 0.1),
                ),
            )
            assertTrue(harness.upsertRubric(reweighted).isSome())
            val afterReweight = assertNotNull(awaitItem())
            val lenaAfterReweight = assertNotNull(afterReweight.resultForStudent("lena"))
            // 0.10*0.92 + 0.80*0.69125 + 0.10*0.96 = 0.741 -> grade 3
            assertClose(0.741, assertNotNull(lenaAfterReweight.result.finalPercentage))
            assertEquals("3", assertNotNull(lenaAfterReweight.result.finalGrade).namedGrade)

            // 1b. Even thirds (fractional weights) recompute: (0.92 + 0.69125 + 0.96) / 3 = 0.8570833 -> grade 2
            val thirds = rubric.copy(criteria = rubric.criteria.map { it.copy(weight = 1.0 / 3.0) }.toPersistentList())
            assertTrue(harness.upsertRubric(thirds).isSome())
            val afterThirds = assertNotNull(awaitItem())
            val lenaAfterThirds = assertNotNull(afterThirds.resultForStudent("lena"))
            assertClose((0.92 + 0.69125 + 0.96) / 3.0, assertNotNull(lenaAfterThirds.result.finalPercentage))
            assertEquals("2", assertNotNull(lenaAfterThirds.result.finalGrade).namedGrade)
            assertEquals(1.0 / 3.0, afterThirds.rubric.criteria[1].weight)

            // 2. Delete Grammar criterion -> its grades are removed and Lena's final % recalculates
            val grammarRemoved = reweighted.copy(
                criteria = persistentListOf(
                    reweighted.criteria[0].copy(weight = 0.5),
                    reweighted.criteria[2].copy(weight = 0.5),
                ),
            )
            assertTrue(harness.upsertRubric(grammarRemoved).isSome())
            val afterDelete = assertNotNull(awaitItem())
            val lenaAfterDelete = assertNotNull(afterDelete.resultForStudent("lena"))
            assertTrue(lenaAfterDelete.result.isFinal)
            assertEquals(3, lenaAfterDelete.result.gradedLeafCount)
            assertEquals(3, lenaAfterDelete.result.totalLeafCount)
            assertTrue(lenaAfterDelete.grades.none { it.criterionId in setOf("accents", "conj", "structure") })
            // 0.50*0.92 + 0.50*0.96 = 0.94 -> grade 1
            assertClose(0.94, assertNotNull(lenaAfterDelete.result.finalPercentage))
            assertEquals("1", assertNotNull(lenaAfterDelete.result.finalGrade).namedGrade)

            // 3. Clearing a grade transitions back to provisional
            assertTrue(harness.clearGrade("ev-1", "lena", "exec").isSome())
            val afterClear = assertNotNull(awaitItem())
            val lenaAfterClear = assertNotNull(afterClear.resultForStudent("lena"))
            assertTrue(lenaAfterClear.result.isProvisional)
            assertFalse(lenaAfterClear.result.isFinal)
            assertEquals(2, lenaAfterClear.result.gradedLeafCount)
            assertClose(0.92, assertNotNull(lenaAfterClear.result.finalPercentage))

            // 4. Deleting evaluation transitions stream to null
            assertTrue(harness.deleteEvaluation("ev-1").isSome())
            assertNull(awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun emits_null_when_evaluation_rubric_or_gradeScale_is_missing_and_filters_stale_non_leaf_grades() = runTest {
        val harness = Harness(this)
        assertNull(harness.getEvaluationResults("missing-ev").first())

        val rubric = specSection6Rubric()
        assertTrue(harness.upsertRubric(rubric).isSome())
        harness.state.seedClass("class-9b", "9b", Student("s1", "S1"))
        assertTrue(harness.upsertEvaluation(Evaluation("ev-1", rubric.id, "Exam", classId = "class-9b")).isSome())

        // Missing grade scale -> null
        assertNull(harness.getEvaluationResults("ev-1").first())

        // Adding grade scale resolves results even with 0 graded criteria
        harness.gradeScaleRepo.addGradeScale(germanScale())
        val resolved = harness.getEvaluationResults("ev-1").first()
        assertNotNull(resolved)
        assertEquals(1, resolved.studentResults.size)
        assertTrue(resolved.studentResults.single().grades.isEmpty())

        // Simulate stale non-leaf grade directly in snapshot -> filtered out of studentResults.grades
        harness.state.snapshot.value = harness.state.snapshot.value.copy(
            grades = persistentListOf(
                CriterionGrade("ev-1", "s1", "vocab", "de-1"),
                CriterionGrade("ev-1", "s1", "exec", "de-2"),
            ),
        )
        val filtered = assertNotNull(harness.getEvaluationResults("ev-1").first())
        assertEquals(listOf("exec"), filtered.studentResults.single().grades.map { it.criterionId })

        // Deleting rubric causes evaluation results to emit null while evaluation still exists
        assertTrue(harness.rubricRepo.deleteRubric(rubric.id).isSome())
        assertNull(harness.getEvaluationResults("ev-1").first())

        // Simulate evaluation referencing a missing rubric directly in snapshot
        harness.state.snapshot.value = harness.state.snapshot.value.copy(
            evaluations = persistentListOf(Evaluation("ev-orphan", "missing-rubric", "Orphan", classId = "class-9b")),
        )
        assertNull(harness.getEvaluationResults("ev-orphan").first())
    }

    private fun assertClose(
        expected: Double,
        actual: Double,
        tolerance: Double = 1e-6,
    ) {
        assertTrue(
            abs(expected - actual) <= tolerance,
            "Expected $expected within $tolerance, but was $actual",
        )
    }
}
