package de.felixlf.gradingscale2.entities.usecases

import arrow.core.left
import de.felixlf.gradingscale2.entities.TestDispatcherProvider
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetEvaluationGradesUseCaseTest {

    private enum class Source { Evaluations, Rubrics, Scales, Grades }

    private val scale = GradeScale(
        id = "scale",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = listOf("A" to 0.81, "B" to 0.5, "F" to 0.0)
            .map { (name, percentage) -> Grade(name, percentage, "scale", "Scale", name) }
            .toPersistentList(),
    )
    private val twoCriteria = Rubric(
        id = "two",
        name = "Vortrag",
        subject = "Deutsch",
        gradeScaleId = "scale",
        criteria = persistentListOf(
            Criterion("c1", "Inhalt", 0.25),
            Criterion("main", "Form", 0.75, persistentListOf(Criterion("c2", "Sprache", 0.5), Criterion("c3", "Folien", 0.5))),
        ),
    )
    private val oneCriterion = Rubric("one", "Test", null, "scale", criteria = persistentListOf(Criterion("c", "All", 1.0)))
    private val emptyScale = GradeScale("empty", "Empty", 10.0, persistentListOf())
    private val onEmptyScale = oneCriterion.copy(id = "on-empty", gradeScaleId = emptyScale.id)
    private val withoutScale = twoCriteria.copy(id = "no-scale", name = "Alt", subject = "Kunst", gradeScaleId = "deleted")

    private val customLevels = oneCriterion.copy(
        id = "custom",
        levelMode = LevelMode.Custom(persistentListOf(CustomLevel("top", "gut", 0.6), CustomLevel("low", "geht so", 0.0))),
    )

    private fun evaluation(id: String, rubricId: String, vararg students: RosterStudent) =
        Evaluation(id, rubricId, "Name of $id", "9b", "9b", persistentListOf(*students))

    private fun member(id: String, name: String) = RosterStudent(Student(id, name))

    private fun leaver(id: String, name: String) = RosterStudent(Student(id, name), leftClass = true)

    /** [level] unknown = a level which the rubric no longer has. */
    private fun grade(evaluationId: String, studentId: String, criterionId: String, exact: Double?, level: String = "unknown") =
        CriterionGrade(evaluationId, studentId, criterionId, level, exact)

    private fun TestScope.createSUT(
        evaluations: List<Evaluation> = emptyList(),
        grades: List<CriterionGrade> = emptyList(),
        silent: Source? = null,
    ): GetEvaluationGradesUseCaseImpl {
        val state = FakeRubricStateHolder()
        state.snapshot.value = state.snapshot.value.copy(
            rubrics = persistentListOf(withoutScale, twoCriteria, oneCriterion, onEmptyScale, customLevels),
            grades = grades.toImmutableList(),
        )
        val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val evaluationRepository =
            object : EvaluationRepository by EvaluationRepositoryImpl(FakeEvaluationDao(state)) {
                override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
                    if (silent == Source.Evaluations) silentFlow() else flowOf(evaluations.toImmutableList())
            }
        val realRubrics = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { backgroundScope })
        val rubricRepository = object : RubricRepository by realRubrics {
            override val rubrics: SharedFlow<ImmutableList<Rubric>> =
                if (silent == Source.Rubrics) MutableSharedFlow() else MutableStateFlow(state.snapshot.value.rubrics)
        }
        val gradeScaleRepository = object : GradeScaleRepository by FakeGradeScaleRepository() {
            override val gradeScales: SharedFlow<ImmutableList<GradeScale>> =
                if (silent == Source.Scales) MutableSharedFlow() else MutableStateFlow(persistentListOf(emptyScale, scale))
        }
        val realGrades = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))
        val gradeRepository = object : CriterionGradeRepository by realGrades {
            override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> =
                if (silent == Source.Grades) silentFlow() else realGrades.getGradesForEvaluations(evaluationIds)
        }
        return GetEvaluationGradesUseCaseImpl(
            evaluationRepository = evaluationRepository,
            rubricRepository = rubricRepository,
            gradeScaleRepository = gradeScaleRepository,
            criterionGradeRepository = gradeRepository,
            dispatcherProvider = dispatcherProvider,
        )
    }

    private fun <T> silentFlow(): Flow<T> = flow { MutableSharedFlow<T>().collect { emit(it) } }

    private suspend fun GetEvaluationGradesUseCaseImpl.read(vararg ids: String): ImmutableList<EvaluationGrades> =
        invoke(persistentListOf(*ids)).getOrNull()!!

    private fun ungraded(student: RosterStudent, criteria: Int) =
        StudentGrades(student, List<String?>(criteria) { null }.toImmutableList(), percentage = null, gradeName = null)

    @Test
    fun only_the_requested_evaluations_are_read_in_the_stored_order() = runTest {
        val sut = createSUT(
            evaluations = listOf("e1", "e2", "e3", "e4").map { evaluation(it, oneCriterion.id, member("ana", "Ana")) },
            grades = listOf(grade("e1", "ana", "c", 0.2), grade("e2", "ana", "c", 0.9), grade("e4", "ana", "c", 0.6)),
        )

        val grades = sut.read("e4", "gone", "e2")

        assertEquals(listOf("e2", "e4"), grades.map { it.evaluationId })
        assertEquals(listOf("Name of e2", "Name of e4"), grades.map { it.evaluationName })
        assertEquals(listOf("9b", "9b"), grades.map { it.className })
        assertEquals(listOf<Double?>(0.9, 0.6), grades.map { it.students.single().percentage })
    }

    @Test
    fun an_evaluation_names_the_scale_its_grades_come_from() = runTest {
        val rubrics = listOf(withoutScale, onEmptyScale, oneCriterion)
        val sut = createSUT(evaluations = rubrics.map { evaluation(it.id, it.id, member("ana", "Ana")) })

        val grades = sut.read(*rubrics.map { it.id }.toTypedArray())

        assertEquals(listOf(null, emptyScale, scale), grades.map { it.gradeScale })
    }

    @Test
    fun without_ids_or_evaluations_the_list_is_empty() = runTest {
        assertEquals(persistentListOf(), createSUT(evaluations = listOf(evaluation("e1", oneCriterion.id))).read())
        assertEquals(persistentListOf(), createSUT().read("e1"))
    }

    @Test
    fun every_status_keeps_its_criteria_and_only_a_finished_student_has_a_result() = runTest {
        val notStarted = member("not", "A")
        val inProgress = member("in", "B")
        val complete = member("complete", "C")
        val unreadable = member("unreadable", "D")
        val sut = createSUT(
            evaluations = listOf(evaluation("e", twoCriteria.id, notStarted, inProgress, complete, unreadable)),
            grades = listOf(
                grade("e", "in", "c1", 0.9),
                grade("e", "in", "c3", 0.1),
                grade("e", "complete", "c1", 1.0),
                grade("e", "complete", "c2", 0.6),
                grade("e", "complete", "c3", 0.8),
                grade("e", "unreadable", "c1", 0.9),
                grade("e", "unreadable", "c2", 1.5),
                grade("e", "unreadable", "c3", 0.9),
            ),
        )

        val grades = sut.read("e").single()

        assertEquals(
            listOf(GradedCriterion("Inhalt", null), GradedCriterion("Sprache", "Form"), GradedCriterion("Folien", "Form")),
            grades.criteria,
        )
        assertEquals(
            listOf(
                ungraded(notStarted, criteria = 3),
                StudentGrades(inProgress, persistentListOf("A", null, "F"), percentage = null, gradeName = null),
                StudentGrades(complete, persistentListOf("A", "B", "B"), percentage = 0.775, gradeName = "B"),
                StudentGrades(unreadable, persistentListOf("A", null, "A"), percentage = null, gradeName = null),
            ),
            grades.students,
        )
    }

    @Test
    fun an_evaluation_whose_rubric_or_scale_is_gone_still_lists_its_students() = runTest {
        val sut = createSUT(
            evaluations = listOf(
                evaluation("no-rubric", "deleted", leaver("lia", "Lia"), member("ana", "Ana")),
                evaluation("no-scale", withoutScale.id, member("ana", "Ana")),
                evaluation("good", oneCriterion.id, member("ana", "Ana")),
            ),
            grades = listOf(grade("no-scale", "ana", "c1", 0.9), grade("good", "ana", "c", 0.9)),
        )

        val (noRubric, noScale, good) = sut.read("no-rubric", "no-scale", "good")

        assertEquals(persistentListOf(), noRubric.criteria)
        assertEquals(listOf(ungraded(member("ana", "Ana"), 0), ungraded(leaver("lia", "Lia"), 0)), noRubric.students)
        assertEquals(persistentListOf(), noScale.criteria)
        assertEquals(listOf(ungraded(member("ana", "Ana"), 0)), noScale.students)
        assertEquals("A", good.students.single().gradeName)
    }

    @Test
    fun students_come_in_the_order_of_the_evaluation_page_and_leavers_only_with_a_grade() = runTest {
        val sut = createSUT(
            evaluations = listOf(
                evaluation(
                    "e",
                    oneCriterion.id,
                    member("zoe", "Zoe"),
                    leaver("ben", "Ben"),
                    member("ana1", "Ana"),
                    leaver("lia", "Lia"),
                    member("ana2", "Ana"),
                ),
            ),
            grades = listOf(grade("e", "ben", "c", 0.5), grade("e", "ana2", "c", 0.9)),
        )

        val students = sut.read("e").single().students

        assertEquals(listOf("ana1", "ana2", "zoe", "ben"), students.map { it.rosterStudent.student.id })
        assertEquals(listOf(null, "A", null, "B"), students.map { it.gradeName })
        assertEquals(true, students.last().rosterStudent.leftClass)
    }

    @Test
    fun a_level_is_named_as_in_the_rubric_and_an_exact_value_without_one_is_looked_up() = runTest {
        val sut = createSUT(
            evaluations = listOf(
                evaluation("scale", oneCriterion.id, member("a", "A"), member("b", "B")),
                evaluation("custom", customLevels.id, member("a", "A"), member("b", "B"), member("c", "C")),
            ),
            grades = listOf(
                grade("scale", "a", "c", exact = null, level = "B"),
                grade("scale", "b", "c", exact = 0.95, level = "B"),
                grade("custom", "a", "c", exact = null, level = "low"),
                grade("custom", "b", "c", exact = 0.6),
                grade("custom", "c", "c", exact = 0.59),
            ),
        )

        val grades = sut.read("scale", "custom")

        assertEquals(
            listOf(listOf("B", "B"), listOf("geht so", "gut", "geht so")),
            grades.map { evaluation -> evaluation.students.map { it.levelNames.single() } },
        )
    }

    @Test
    fun a_scale_without_a_fitting_grade_gives_a_percentage_only() = runTest {
        val sut = createSUT(
            evaluations = listOf(evaluation("e", onEmptyScale.id, member("a", "A"))),
            grades = listOf(grade("e", "a", "c", 0.5)),
        )

        val student = sut.read("e").single().students.single()

        assertEquals(0.5, student.percentage)
        assertEquals(null, student.gradeName)
    }

    @Test
    fun a_read_which_gives_nothing_in_time_is_an_error() = runTest {
        Source.entries.forEach { source ->
            val started = testScheduler.currentTime

            val result = createSUT(evaluations = listOf(evaluation("e1", oneCriterion.id)), silent = source)(persistentListOf("e1"))

            assertEquals(DataExportError.ReadFailed.left(), result, "$source")
            assertEquals(5_000L, testScheduler.currentTime - started, "$source")
        }
    }

    @Test
    fun a_grade_whose_level_is_gone_leaves_its_cell_empty_and_without_a_result_unless_it_has_an_exact_value() = runTest {
        val ana = member("ana", "Ana")
        val zoe = member("zoe", "Zoe")
        val leaver = leaver("lia", "Lia")
        fun gone(student: String, criterion: String, exact: Double? = null) = grade("e", student, criterion, exact, level = "gone")
        val sut = createSUT(
            evaluations = listOf(evaluation("e", twoCriteria.id, leaver, zoe, ana)),
            grades = listOf(
                gone("zoe", "c1"),
                gone("zoe", "c2"),
                gone("zoe", "c3"),
                gone("lia", "c1"),
                gone("ana", "c1", exact = 1.0),
                gone("ana", "c2", exact = 0.6),
                gone("ana", "c3", exact = 0.8),
            ),
        )

        val students = sut.read("e").single().students

        assertEquals(
            listOf(
                StudentGrades(ana, persistentListOf("A", "B", "B"), percentage = 0.775, gradeName = "B"),
                ungraded(zoe, criteria = 3),
                // Listed, although none of it counts: the grade is still stored.
                ungraded(leaver, criteria = 3),
            ),
            students,
        )
    }
}
