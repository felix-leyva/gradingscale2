package de.felixlf.gradingscale2.entities.usecases

import arrow.core.left
import de.felixlf.gradingscale2.entities.TestDispatcherProvider
import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.GradesCsvExport
import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts
import de.felixlf.gradingscale2.entities.features.export.LenientCsvParser
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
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
import kotlin.test.assertTrue

class ExportGradesAsCsvUseCaseTest {

    private enum class Source { Evaluations, Rubrics, Scales, Grades }

    private val texts = GradesCsvTexts(
        classHeader = "Klasse",
        evaluationHeader = "Bewertung",
        rubricHeader = "Raster",
        subjectHeader = "Fach",
        studentHeader = "Name",
        leftClassHeader = "Weg",
        statusHeader = "Stand",
        gradedCriteriaHeader = "Bewertet",
        totalCriteriaHeader = "Kriterien",
        percentHeader = "Prozent",
        gradeHeader = "Note",
        yes = "ja",
        notStarted = "offen",
        inProgress = "teilweise",
        complete = "fertig",
        unreadable = "unlesbar",
        notCalculated = "nicht berechnet",
    )
    private val header = listOf(
        "Klasse", "Bewertung", "Raster", "Fach", "Name", "Weg", "Stand", "Bewertet", "Kriterien", "Prozent", "Note",
    )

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
        criteria = persistentListOf(Criterion("c1", "Inhalt", 0.25), Criterion("c2", "Form", 0.75)),
    )
    private val oneCriterion = Rubric("one", "Test", null, "scale", criteria = persistentListOf(Criterion("c", "All", 1.0)))
    private val emptyScale = GradeScale("empty", "Empty", 10.0, persistentListOf())
    private val onEmptyScale = oneCriterion.copy(id = "on-empty", gradeScaleId = emptyScale.id)
    private val withoutScale = twoCriteria.copy(id = "no-scale", name = "Alt", subject = "Kunst", gradeScaleId = "deleted")

    private fun evaluation(id: String, rubricId: String, vararg students: RosterStudent) =
        Evaluation(id, rubricId, "Name of $id", "9b", "9b", persistentListOf(*students))

    private fun member(id: String, name: String) = RosterStudent(Student(id, name))

    private fun leaver(id: String, name: String) = RosterStudent(Student(id, name), leftClass = true)

    private fun grade(evaluationId: String, studentId: String, criterionId: String, exact: Double) =
        CriterionGrade(evaluationId, studentId, criterionId, "A", exact)

    private fun TestScope.createSUT(
        evaluations: List<Evaluation> = emptyList(),
        grades: List<CriterionGrade> = emptyList(),
        silent: Source? = null,
    ): ExportGradesAsCsvUseCaseImpl {
        val state = FakeRubricStateHolder()
        state.snapshot.value = state.snapshot.value.copy(
            rubrics = persistentListOf(withoutScale, twoCriteria, oneCriterion, onEmptyScale),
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
        return ExportGradesAsCsvUseCaseImpl(
            evaluationRepository = evaluationRepository,
            rubricRepository = rubricRepository,
            gradeScaleRepository = gradeScaleRepository,
            criterionGradeRepository = gradeRepository,
            dispatcherProvider = dispatcherProvider,
        )
    }

    private fun <T> silentFlow(): Flow<T> = flow { MutableSharedFlow<T>().collect { emit(it) } }

    private fun GradesCsvExport.lines(dialect: CsvDialect): List<List<String>> =
        LenientCsvParser.parse(file.content.removePrefix("\uFEFF"), dialect.delimiter)

    @Test
    fun one_row_per_listed_student_with_the_status_and_result_the_app_shows() = runTest {
        val sut = createSUT(
            evaluations = listOf(
                evaluation("gone", "deleted-rubric", leaver("lia", "Lia"), member("ana1", "Ana")),
                evaluation("old", withoutScale.id, member("ana1", "Ana")),
                evaluation(
                    "good",
                    twoCriteria.id,
                    member("zoe", "Zoe"),
                    member("ana1", "Ana"),
                    leaver("lia", "Lia"),
                    leaver("ben", "Ben"),
                    member("ana2", "Ana"),
                ),
            ),
            grades = listOf(
                grade("good", "zoe", "c1", 0.6),
                grade("good", "zoe", "c2", 0.6),
                grade("good", "ben", "c1", 0.9),
                grade("good", "ana2", "c1", 1.5),
                grade("good", "ana2", "c2", 0.9),
                grade("old", "ana1", "c1", 0.9),
            ),
        )

        val export = sut(texts, CsvDialect.Comma).getOrNull()!!

        assertEquals(
            listOf(
                header,
                listOf("9b", "Name of gone", "", "", "Ana", "", "nicht berechnet", "", "", "", ""),
                listOf("9b", "Name of gone", "", "", "Lia", "ja", "nicht berechnet", "", "", "", ""),
                listOf("9b", "Name of old", "Alt", "Kunst", "Ana", "", "nicht berechnet", "", "", "", ""),
                listOf("9b", "Name of good", "Vortrag", "Deutsch", "Ana", "", "offen", "0", "2", "", ""),
                listOf("9b", "Name of good", "Vortrag", "Deutsch", "Ana", "", "unlesbar", "1", "2", "", ""),
                listOf("9b", "Name of good", "Vortrag", "Deutsch", "Zoe", "", "fertig", "2", "2", "60", "B"),
                listOf("9b", "Name of good", "Vortrag", "Deutsch", "Ben", "ja", "teilweise", "1", "2", "", ""),
            ),
            export.lines(CsvDialect.Comma),
        )
        assertEquals(7, export.rowCount)
        assertEquals(3, export.notCalculatedCount)
        assertEquals(1, export.unreadableCount)
    }

    @Test
    fun the_percent_never_reaches_a_threshold_which_the_grade_has_not() = runTest {
        val sut = createSUT(
            evaluations = listOf(
                evaluation("e1", oneCriterion.id, member("a", "A"), member("b", "B")),
                evaluation("e2", twoCriteria.id, member("c", "C")),
                evaluation("e3", onEmptyScale.id, member("d", "D")),
            ),
            grades = listOf(
                grade("e1", "a", "c", 8.1 / 10),
                grade("e1", "b", "c", 0.80999),
                grade("e2", "c", "c1", 0.27),
                grade("e2", "c", "c2", 0.99),
                grade("e3", "d", "c", 0.5),
            ),
        )

        val rows = sut(texts, CsvDialect.Semicolon).getOrNull()!!.lines(CsvDialect.Semicolon).drop(1)

        // The last scale has no grades, so there is a result without a grade.
        assertEquals(
            listOf(listOf("81", "A"), listOf("80,99", "B"), listOf("81", "A"), listOf("50", "")),
            rows.map { it.takeLast(2) },
        )
    }

    @Test
    fun without_evaluations_the_file_holds_the_header_only() = runTest {
        val export = createSUT()(texts, CsvDialect.Semicolon).getOrNull()!!

        assertEquals(listOf(header), export.lines(CsvDialect.Semicolon))
        assertEquals(0, export.rowCount)
        assertEquals(0, export.notCalculatedCount)
        assertEquals(0, export.unreadableCount)
        assertEquals("text/csv", export.file.mimeType)
        assertTrue(Regex("gradingscale-grades-\\d{4}-\\d{2}-\\d{2}\\.csv").matches(export.file.name), export.file.name)
    }

    @Test
    fun a_read_which_gives_nothing_in_time_fails_the_export() = runTest {
        Source.entries.forEach { source ->
            val started = testScheduler.currentTime

            val result = createSUT(evaluations = listOf(evaluation("e1", oneCriterion.id)), silent = source)(texts, CsvDialect.Comma)

            assertEquals(DataExportError.ReadFailed.left(), result, "$source")
            assertEquals(5_000L, testScheduler.currentTime - started, "$source")
        }
    }

    @Test
    fun a_student_whose_only_grades_have_no_level_any_more_is_in_progress_and_not_open() = runTest {
        val sut = createSUT(
            evaluations = listOf(evaluation("e1", twoCriteria.id, member("ana", "Ana"), member("zoe", "Zoe"))),
            grades = listOf(CriterionGrade("e1", "zoe", "c1", "gone"), CriterionGrade("e1", "zoe", "c2", "gone")),
        )

        val rows = sut(texts, CsvDialect.Comma).getOrNull()!!.lines(CsvDialect.Comma).drop(1)

        assertEquals(
            listOf(listOf("Ana", "", "offen", "0", "2", "", ""), listOf("Zoe", "", "teilweise", "0", "2", "", "")),
            rows.map { it.drop(4) },
        )
    }
}
