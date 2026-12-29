package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.MockGradeScaleDao
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SaveEditedRubricUseCaseTest {

    private class Harness(scope: TestScope) {
        val state = FakeRubricStateHolder()
        private val rubricRepo = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
        private val evalRepo = EvaluationRepositoryImpl(FakeEvaluationDao(state))
        private val gradeRepo = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))
        val upsertRubric = UpsertRubricUseCaseImpl(rubricRepo) { "generated" }
        val upsertEvaluation = UpsertEvaluationUseCaseImpl(evalRepo) { "generated-eval" }
        val deleteEvaluation = DeleteEvaluationUseCaseImpl(evalRepo)
        val setGrade = SetCriterionGradeUseCaseImpl(gradeRepo)
        val getRubric = GetRubricUseCaseImpl(rubricRepo)
        private val scaleRepo = GradeScaleRepositoryImpl(MockGradeScaleDao(persistentListOf()), scope.backgroundScope)
        val sut = SaveEditedRubricUseCaseImpl(rubricRepo, gradeRepo, upsertRubric, scaleRepo)

        val grades: List<CriterionGrade> get() = state.snapshot.value.grades
    }

    private fun main(id: String, weight: Double, vararg subs: Criterion) =
        Criterion(id = id, name = id, weight = weight, subCriteria = subs.toList().toPersistentList())

    private fun leaf(id: String, weight: Double) = Criterion(id = id, name = id, weight = weight)

    private val oralExam = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(
            main("vocab", 0.3, leaf("range", 0.6), leaf("choice", 0.4)),
            main("grammar", 0.4, leaf("accents", 0.25), leaf("conj", 0.5), leaf("structure", 0.25)),
            leaf("exec", 0.3),
        ),
        isDraft = true,
    )
    private val distractorRubric = Rubric(id = "r-dist", name = "Other", gradeScaleId = "de", criteria = persistentListOf(leaf("d-1", 1.0)))

    private fun grade(evaluationId: String, studentId: String, criterionId: String, levelKey: String = "de-1") =
        CriterionGrade(evaluationId, studentId, criterionId, levelKey)

    /** Distractor grades (another rubric, other criteria) are seeded before the target ones. */
    private val distractorGrades = listOf(grade("ev-dist", "s1", "d-1"), grade("ev-1", "s1", "range"), grade("ev-1", "s2", "exec"))
    private val accentsGrades = listOf(grade("ev-1", "s1", "accents"), grade("ev-2", "s1", "accents", "de-3"))
    private val conjGrades = listOf(grade("ev-1", "s2", "conj", "de-2"))
    private val structureGrades = listOf(grade("ev-1", "s1", "structure"), grade("ev-2", "s1", "structure", "de-4"))
    private val execGrades = listOf(grade("ev-2", "s1", "exec", "de-5"))

    private suspend fun TestScope.seededHarness(): Harness {
        val harness = Harness(this)
        assertTrue(harness.upsertRubric(distractorRubric).isSome())
        assertTrue(harness.upsertRubric(oralExam).isSome())
        harness.state.seedClass("class-1", "9a", Student("s1", "Anna"), Student("s2", "Ben"))
        assertTrue(harness.upsertEvaluation(Evaluation("ev-dist", "r-dist", "Other", classId = "class-1")).isSome())
        assertTrue(harness.upsertEvaluation(Evaluation("ev-1", "r-1", "9a", classId = "class-1")).isSome())
        assertTrue(harness.upsertEvaluation(Evaluation("ev-2", "r-1", "9b", classId = "class-1")).isSome())
        (distractorGrades + accentsGrades + conjGrades + structureGrades + execGrades).forEach {
            assertTrue(harness.setGrade(it).isSome(), "seed $it")
        }
        return harness
    }

    private val withoutAccents = oralExam.copy(
        criteria = persistentListOf(
            oralExam.criteria[0],
            main("grammar", 0.4, leaf("conj", 0.5), leaf("structure", 0.5)),
            oralExam.criteria[2],
        ),
    )

    private val withoutGrammar = oralExam.copy(
        criteria = persistentListOf(oralExam.criteria[0].copy(weight = 0.5), oralExam.criteria[2].copy(weight = 0.5)),
    )

    @Test
    fun save_noLostLeaves_returnsEmpty_andPersists() = runTest {
        val harness = seededHarness()
        val gradesBefore = harness.grades

        val result = harness.sut(oralExam, oralExam.copy(name = "Renamed"), persistentListOf())

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), result)
        val stored = harness.getRubric("r-1").first()!!
        assertEquals("Renamed", stored.name)
        assertTrue(stored.isDraft)
        assertEquals(gradesBefore, harness.grades)
    }

    @Test
    fun save_removedSub_returnsItsGradesOnly() = runTest {
        val harness = seededHarness()

        val result = harness.sut(oralExam, withoutAccents, persistentListOf())

        assertEquals(Some(EditedRubricSave(accentsGrades.toImmutableList(), persistentListOf())), result)
        assertTrue(harness.grades.none { it.criterionId == "accents" })
        assertEquals(distractorGrades + conjGrades + structureGrades + execGrades, harness.grades)
    }

    @Test
    fun save_removedMainWithThreeGradedSubs() = runTest {
        val harness = seededHarness()

        val result = harness.sut(oralExam, withoutGrammar, persistentListOf())

        val removed = result.getOrNull()!!.removed
        assertEquals((accentsGrades + conjGrades + structureGrades).toSet(), removed.toSet())
        assertEquals(5, removed.size)
        assertEquals(distractorGrades + execGrades, harness.grades)
    }

    @Test
    fun save_leafGainsFirstSub_returnsMainGrades() = runTest {
        val harness = seededHarness()
        val execWithSub = oralExam.copy(
            criteria = persistentListOf(oralExam.criteria[0], oralExam.criteria[1], main("exec", 0.3, leaf("exec-sub", 1.0))),
        )

        val result = harness.sut(oralExam, execWithSub, persistentListOf())

        assertEquals(
            (distractorGrades.filter { it.criterionId == "exec" } + execGrades).toSet(),
            result.getOrNull()!!.removed.toSet(),
        )
        assertTrue(harness.grades.none { it.criterionId == "exec" })
    }

    @Test
    fun save_restore_reinsertsLeavesOnly_idempotent() = runTest {
        val harness = seededHarness()
        val removed = harness.sut(oralExam, withoutGrammar, persistentListOf()).getOrNull()!!.removed
        val stillAbsent = grade("ev-1", "s2", "ghost")
        val restore = (listOf(stillAbsent) + removed).toImmutableList()

        val undo = harness.sut(withoutGrammar, oralExam, restore)

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), undo)
        assertEquals((distractorGrades + execGrades + removed).toSet(), harness.grades.toSet())
        assertEquals(harness.grades.size, harness.grades.toSet().size)

        val again = harness.sut(oralExam, oralExam, restore)

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), again)
        assertEquals(distractorGrades.size + execGrades.size + removed.size, harness.grades.size)
    }

    @Test
    fun save_invalidRestore_isReported_notFatal() = runTest {
        val harness = seededHarness()
        val withoutStructure = oralExam.copy(
            criteria = persistentListOf(
                oralExam.criteria[0],
                main("grammar", 0.4, leaf("accents", 0.5), leaf("conj", 0.5)),
                oralExam.criteria[2],
            ),
        )
        val (validY1, invalidY2) = harness.sut(oralExam, withoutStructure, persistentListOf()).getOrNull()!!.removed
        assertEquals(structureGrades, listOf(validY1, invalidY2))
        // Y2's evaluation is deleted: an invalid grade target, not a failing store.
        assertTrue(harness.deleteEvaluation("ev-2").isSome())
        val remainingAccents = accentsGrades.filter { it.evaluationId == "ev-1" }

        val result = harness.sut(withoutStructure, withoutAccents, persistentListOf(validY1, invalidY2))

        assertEquals(Some(EditedRubricSave(remainingAccents.toImmutableList(), persistentListOf(invalidY2))), result)
        assertTrue(validY1 in harness.grades)
        assertTrue(invalidY2 !in harness.grades)
        assertEquals(withoutAccents, harness.getRubric("r-1").first())
    }

    @Test
    fun save_rubricWriteFails_returnsNone_deletesAndRestoresNothing() = runTest {
        val harness = seededHarness()
        val gradesBefore = harness.grades
        harness.state.shouldFail = true

        val result = harness.sut(oralExam, withoutAccents, persistentListOf(grade("ev-1", "s2", "range")))

        assertEquals(None, result)
        harness.state.shouldFail = false
        assertEquals(gradesBefore, harness.grades)
        assertEquals(oralExam, harness.getRubric("r-1").first())
    }

    @Test
    fun save_rubricNotStoredYet_returnsEmptyResult() = runTest {
        val harness = Harness(this)
        assertTrue(harness.upsertRubric(distractorRubric).isSome())

        val result = harness.sut(oralExam, oralExam, persistentListOf())

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), result)
        assertEquals(oralExam, harness.getRubric("r-1").first())
    }

    @Test
    fun save_blankId_isAProgrammerError() = runTest {
        val harness = Harness(this)

        assertFailsWith<IllegalArgumentException> { harness.sut(oralExam, oralExam.copy(id = " "), persistentListOf()) }
    }

    @Test
    fun save_keepsAGradeWhoseLevelIsGone() = runTest {
        val harness = seededHarness()
        val gone = grade("ev-2", "s2", "exec", levelKey = "gone")
        assertTrue(harness.setGrade(gone).isSome())

        val result = harness.sut(oralExam, oralExam.copy(name = "Renamed", gradeScaleId = "other"), persistentListOf())

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), result)
        assertTrue(gone in harness.grades)
    }
}
