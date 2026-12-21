package de.felixlf.gradingscale2.entities.repositories

import app.cash.turbine.test
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RubricRepositoriesTest {

    @Test
    fun rubricRepository_shares_stream_retries_with_backoff_and_respects_stopTimeout_boundary() = runTest {
        val distractor = Rubric("r-0", "Distractor", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-0", "D", 1.0)))
        val target = Rubric("r-1", "Oral exam", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-1", "Grammar", 1.0)))
        var listCalls = 0
        var byIdCalls = 0
        val activeCollectors = MutableStateFlow(0)
        val rubricsState = MutableStateFlow<ImmutableList<Rubric>>(persistentListOf(distractor, target))

        val flakyDao = object : RubricDao {
            override fun getRubrics(): Flow<ImmutableList<Rubric>> = flow {
                activeCollectors.update { it + 1 }
                try {
                    if (listCalls++ < 2) {
                        throw IllegalStateException("Transient rubric DB error #$listCalls")
                    }
                    rubricsState.collect { emit(it) }
                    awaitCancellation()
                } finally {
                    activeCollectors.update { it - 1 }
                }
            }

            override fun getRubricById(id: String): Flow<Rubric?> = flow {
                if (byIdCalls++ == 0) {
                    throw IllegalStateException("Transient getRubricById error")
                }
                rubricsState.map { list -> list.firstOrNull { it.id == id } }.collect { emit(it) }
            }

            override suspend fun upsertRubric(rubric: Rubric): Option<Unit> = Some(Unit)
            override suspend fun deleteRubric(rubricId: String): Option<Unit> = Some(Unit)
            override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> =
                rubricsState.map { persistentListOf() }
            override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> = Some(Unit)
            override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> = Some(Unit)
            override suspend fun deleteDescriptorsForCriterion(rubricId: String, criterionId: String): Option<Unit> = Some(Unit)
        }

        val repository = RubricRepositoryImpl(
            rubricDao = flakyDao,
            scopeFactory = RepositoryScopeFactory { backgroundScope },
        )

        val job1 = launch { repository.rubrics.collect {} }
        runCurrent()
        // 2 transient failures -> 50ms + 100ms backoff
        assertEquals(1, listCalls)
        advanceTimeBy(49L)
        runCurrent()
        assertEquals(1, listCalls)
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(2, listCalls)
        advanceTimeBy(100L)
        runCurrent()
        assertEquals(3, listCalls)
        assertEquals(1, activeCollectors.value)

        // Second concurrent subscriber shares the single upstream collector and receives replayed data
        repository.rubrics.test {
            assertEquals(listOf(distractor, target), awaitItem())
            assertEquals(1, activeCollectors.value)
            cancelAndIgnoreRemainingEvents()
        }

        job1.cancelAndJoin()
        // stopTimeoutMillis = 5_000L boundary
        advanceTimeBy(4_999L)
        runCurrent()
        assertEquals(1, activeCollectors.value)
        advanceTimeBy(2L)
        runCurrent()
        assertEquals(0, activeCollectors.value)

        // getRubricById recovers from transient error, finds target past distractor, and deduplicates
        repository.getRubricById("r-1").test {
            assertEquals(target, awaitItem())
            assertEquals(2, byIdCalls)
            rubricsState.value = persistentListOf(distractor.copy(name = "Changed distractor"), target)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(repository.getRubricById("missing").first())
    }

    @Test
    fun retryTransientErrors_rethrows_CancellationException_and_non_Exception_Errors() = runTest {
        val cancelFlow = flow<Int> { throw CancellationException("cancelled") }.retryTransientErrors("cancel")
        assertFailsWith<CancellationException> { cancelFlow.first() }

        val errorFlow = flow<Int> { throw AssertionError("fatal") }.retryTransientErrors("error")
        assertFailsWith<AssertionError> { errorFlow.first() }
    }

    @Test
    fun rubric_evaluation_and_grade_repositories_delegate_crud_and_failure_paths() = runTest {
        val state = FakeRubricStateHolder()
        val rubricRepo = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { backgroundScope })
        val evalRepo = EvaluationRepositoryImpl(FakeEvaluationDao(state), FakeTransitionalEvaluationClassDao(state))
        val gradeRepo = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))

        val distractorRubric = Rubric("r-0", "Distractor", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-0", "D", 1.0)))
        val rubric = Rubric("r-1", "Oral exam", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-1", "Grammar", 1.0)))
        assertEquals(Some("r-0"), rubricRepo.upsertRubric(distractorRubric))
        assertEquals(Some("r-1"), rubricRepo.upsertRubric(rubric))

        val d1 = Descriptor("r-1", "c-1", "g1", "Fluent")
        val d2 = Descriptor("r-1", "c-1", "g2", "Clear")
        assertTrue(rubricRepo.upsertDescriptor(d1).isSome())
        assertTrue(rubricRepo.upsertDescriptors(listOf(d2)).isSome())
        assertEquals(listOf(d1, d2), rubricRepo.getDescriptorsForRubric("r-1").first())
        assertTrue(rubricRepo.deleteDescriptorsForCriterion("r-1", "c-1").isSome())
        assertTrue(rubricRepo.getDescriptorsForRubric("r-1").first().isEmpty())

        state.seedClass("class-9a", "9a", Student("st-0", "Max"))
        state.seedClass("class-9b", "9b", Student("st-1", "Lena"))
        assertEquals(Some("ev-0"), evalRepo.upsertEvaluation(Evaluation("ev-0", "r-0", "Dist", classId = "class-9a")))
        assertEquals(Some("ev-1"), evalRepo.upsertEvaluation(Evaluation("ev-1", "r-1", "Oral", classId = "class-9b")))
        val evalDist = Evaluation("ev-0", "r-0", "Dist", "class-9a", "9a", persistentListOf(RosterStudent(Student("st-0", "Max"))))
        val evaluation = Evaluation("ev-1", "r-1", "Oral", "class-9b", "9b", persistentListOf(RosterStudent(Student("st-1", "Lena"))))
        assertEquals(listOf(evalDist, evaluation), evalRepo.getAllEvaluations().first())
        assertEquals(listOf(evaluation), evalRepo.getEvaluationsByRubricId("r-1").first())
        assertEquals(evaluation, evalRepo.getEvaluationById("ev-1").first())

        val gDist = CriterionGrade("ev-0", "st-0", "c-0", "g1", 0.5)
        val grade = CriterionGrade("ev-1", "st-1", "c-1", "g1", 0.95)
        assertTrue(gradeRepo.upsertCriterionGrade(gDist).isSome())
        assertTrue(gradeRepo.upsertCriterionGrade(grade).isSome())
        assertEquals(listOf(grade), gradeRepo.getGradesForEvaluation("ev-1").first())
        assertEquals(listOf(grade), gradeRepo.getGradesForEvaluations(listOf("ev-1")).first())
        assertEquals(listOf(grade), gradeRepo.getGradesForStudent("ev-1", "st-1").first())
        assertEquals(listOf(grade), gradeRepo.getGradesForCriteria(listOf("c-1")).first())

        assertTrue(gradeRepo.deleteCriterionGrade("ev-1", "st-1", "c-1").isSome())
        assertTrue(gradeRepo.getGradesForEvaluation("ev-1").first().isEmpty())

        assertTrue(gradeRepo.upsertCriterionGrade(grade).isSome())
        assertTrue(gradeRepo.deleteGradesForStudent("ev-1", "st-1").isSome())
        assertTrue(gradeRepo.getGradesForEvaluation("ev-1").first().isEmpty())

        assertTrue(gradeRepo.upsertCriterionGrade(grade).isSome())
        assertTrue(gradeRepo.deleteGradesForCriteria(listOf("c-1")).isSome())
        assertTrue(gradeRepo.getGradesForEvaluation("ev-1").first().isEmpty())

        assertTrue(gradeRepo.upsertCriterionGrade(grade).isSome())
        assertTrue(gradeRepo.deleteGradesForEvaluation("ev-1").isSome())
        assertTrue(gradeRepo.getGradesForEvaluation("ev-1").first().isEmpty())
        assertEquals(listOf(gDist), gradeRepo.getGradesForEvaluation("ev-0").first())

        // Failure propagation
        state.shouldFail = true
        assertTrue(rubricRepo.upsertRubric(rubric).isNone())
        assertTrue(rubricRepo.deleteRubric("r-1").isNone())
        assertTrue(evalRepo.upsertEvaluation(evaluation).isNone())
        assertTrue(evalRepo.deleteEvaluation("ev-1").isNone())
        assertTrue(gradeRepo.upsertCriterionGrade(grade).isNone())
        assertTrue(gradeRepo.deleteCriterionGrade("ev-1", "st-1", "c-1").isNone())
        state.shouldFail = false

        assertTrue(evalRepo.deleteEvaluation("ev-1").isSome())
        assertTrue(rubricRepo.deleteRubric("r-1").isSome())
    }

    @Test
    fun defaultRepositoryScopeFactory_builds_supervised_scope() {
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
            override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val scope = DefaultRepositoryScopeFactory(dispatchers)("TestScope")
        assertTrue(scope.coroutineContext[kotlinx.coroutines.Job]?.isActive == true)
    }

    @Test
    fun student_and_class_repositories_delegate_and_retry_transient_read_errors() = runTest {
        val state = FakeRubricStateHolder()
        var studentReads = 0
        val flakyStudentDao = object : StudentDao by FakeStudentDao(state) {
            override fun getAllStudents(): Flow<ImmutableList<Student>> = flow {
                if (studentReads++ == 0) throw IllegalStateException("Transient student read")
                emit(state.snapshot.value.students)
            }
        }
        val studentRepo = StudentRepositoryImpl(flakyStudentDao)
        val classRepo = SchoolClassRepositoryImpl(FakeSchoolClassDao(state))
        val ben = Student("st-0", "Ben")
        val lena = Student("st-1", "Lena")

        assertTrue(studentRepo.upsertStudents(listOf(ben, lena)).isSome())
        assertEquals(listOf(ben, lena), studentRepo.getAllStudents().first())
        assertEquals(2, studentReads)
        assertEquals(lena, studentRepo.getStudentById("st-1").first())

        val schoolClass = SchoolClass("class-9b", "9b", studentIds = persistentListOf("st-1"))
        val newStudent = Student("st-2", "Mia")
        assertTrue(classRepo.upsertClass(schoolClass.copy(studentIds = persistentListOf("st-1", "st-2")), listOf(newStudent)).isSome())
        assertEquals(listOf("st-1", "st-2"), classRepo.getClassById("class-9b").first()?.studentIds?.toList())
        assertEquals(listOf("class-9b"), classRepo.getAllClasses().first().map { it.id })
        assertNull(classRepo.getClassById("missing").first())

        assertTrue(studentRepo.deleteStudent("st-2").isSome())
        assertEquals(listOf("st-1"), classRepo.getClassById("class-9b").first()?.studentIds?.toList())
        assertTrue(classRepo.deleteClass("class-9b").isSome())
        assertTrue(classRepo.getAllClasses().first().isEmpty())

        state.shouldFail = true
        assertTrue(studentRepo.upsertStudents(listOf(ben)).isNone())
        assertTrue(studentRepo.deleteStudent("st-0").isNone())
        assertTrue(classRepo.upsertClass(schoolClass, emptyList()).isNone())
        assertTrue(classRepo.deleteClass("class-9b").isNone())
    }

    @Test
    fun evaluation_repository_transitional_methods_delegate_to_the_transitional_dao() = runTest {
        val state = FakeRubricStateHolder()
        val evalRepo = EvaluationRepositoryImpl(FakeEvaluationDao(state), FakeTransitionalEvaluationClassDao(state))
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(Rubric("r-1", "Oral", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-1", "G", 1.0)))),
        )
        state.seedClass("class-1", "9b", Student("st-1", "Lena"))

        val newClass = SchoolClass("class-2", "10a", studentIds = persistentListOf("st-1"))
        assertEquals(Some("ev-1"), evalRepo.insertWithNewClass(Evaluation("ev-1", "r-1", "Oral", classId = "class-2"), newClass))
        assertTrue(evalRepo.updateDetails("ev-1", "Renamed", "10b").isSome())
        assertEquals("10b", evalRepo.getEvaluationById("ev-1").first()?.className)
        assertTrue(evalRepo.removeRosterStudent("ev-1", "st-1").isSome())
        assertTrue(evalRepo.getEvaluationById("ev-1").first()?.students.orEmpty().isEmpty())
        assertEquals(listOf("insertWithNewClass", "updateDetails", "removeRosterStudent"), state.writes)

        state.shouldFail = true
        assertTrue(evalRepo.insertWithNewClass(Evaluation("ev-2", "r-1", "X", classId = "class-3"), newClass.copy(id = "class-3")).isNone())
        assertTrue(evalRepo.updateDetails("ev-1", "X", "Y").isNone())
        assertTrue(evalRepo.removeRosterStudent("ev-1", "st-1").isNone())
    }
}
