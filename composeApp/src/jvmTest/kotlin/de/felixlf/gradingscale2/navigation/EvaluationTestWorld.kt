package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatter
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.RubricMergeReport
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUsageUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreScaleError
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.calculator.api.CalculatorScreenEntry
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.feature.export.di.exportFeatureModule
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.rubric.di.rubricFeatureModule
import de.felixlf.gradingscale2.feature.weightedcalculator.api.WeightedCalculatorScreenEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.dsl.module

/**
 * The real modules of the classes and the rubric feature on one stored class, one rubric and one evaluation. It lives
 * longer than a test process, as the database does.
 */
internal class EvaluationTestWorld(vararg studentNames: String) {
    private val students = studentNames.map { Student(id = it, name = it) }

    val schoolClass = MutableStateFlow(SchoolClass(id = CLASS_ID, name = "9b", studentIds = students.map { it.id }.toPersistentList()))
    val isClassDeleted = MutableStateFlow(false)

    /** Without students, for the list of classes only. */
    val otherClasses = MutableStateFlow<ImmutableList<SchoolClass>>(persistentListOf())

    val rubrics = MutableStateFlow<ImmutableList<Rubric>>(
        persistentListOf(
            Rubric(
                id = RUBRIC_ID,
                name = "Oral exam",
                gradeScaleId = TestGradeScales.first.id,
                criteria = persistentListOf(Criterion(id = "c1", name = "Fluency", weight = 1.0)),
            ),
        ),
    )
    val gradeScales = MutableStateFlow<ImmutableList<GradeScale>>(persistentListOf(TestGradeScales.second, TestGradeScales.first))

    /** What the editor tried to write, in order, also when it failed. */
    val savedRubrics = mutableListOf<Rubric>()

    /** What the wizard stored, in order. */
    val createdRubrics = mutableListOf<Rubric>()

    /** Of rubrics and grades. */
    var failsToSave = false

    /** The write or deletion of a rubric waits for it: a slow phone. */
    var slowSave: CompletableDeferred<Unit>? = null
    val grades = MutableStateFlow<List<CriterionGrade>>(emptyList())

    val snackbarHostState = SnackbarHostState()

    /** What the export windows saved, in order; cells of a row are joined with "|". */
    val savedFiles = mutableListOf<ExportFile>()
    val shownMessages = mutableListOf<UiText>()

    /** The scale that was looked at last in Grades List. */
    var lastSelectedScaleId: String? = null

    /** Name by id, in the order of creation; all of them are for [schoolClass]. */
    val evaluations = MutableStateFlow(mapOf(EVALUATION_ID to EVALUATION_NAME))

    /** One evaluation of an archived class, for the list only. */
    var hasArchivedEvaluation = false

    private fun evaluationsOf(stored: SchoolClass, names: Map<String, String>): List<Evaluation> = names.map { (id, name) ->
        Evaluation(
            id = id,
            rubricId = RUBRIC_ID,
            name = name,
            classId = stored.id,
            className = stored.name,
            students = membersOf(stored).map { RosterStudent(it) }.toPersistentList(),
        )
    }

    private val storedEvaluations = combine(schoolClass, evaluations, ::evaluationsOf)

    private fun membersOf(stored: SchoolClass) = students.filter { it.id in stored.studentIds }

    private fun resultsOf(evaluation: Evaluation, rubric: Rubric, gradeScale: GradeScale, grades: List<CriterionGrade>) = EvaluationResults(
        evaluation = evaluation,
        rubric = rubric,
        gradeScale = gradeScale,
        studentResults = evaluation.students.map { (student) ->
            val studentGrades = grades.filter { it.evaluationId == evaluation.id && it.studentId == student.id }.toImmutableList()
            StudentEvaluationResult(student, studentGrades, RubricCalculator.calculate(rubric, gradeScale, studentGrades))
        }.toImmutableList(),
    )

    private fun rubric(id: String): Flow<Rubric?> = rubrics.map { stored -> stored.firstOrNull { it.id == id } }

    private fun results(evaluationId: String): Flow<EvaluationResults?> =
        combine(storedEvaluations, rubrics, gradeScales, grades) { evaluations, rubrics, scales, grades ->
            val evaluation = evaluations.firstOrNull { it.id == evaluationId }
            val rubric = rubrics.firstOrNull { it.id == evaluation?.rubricId }
            val scale = scales.firstOrNull { it.id == rubric?.gradeScaleId }
            if (evaluation == null || rubric == null || scale == null) null else resultsOf(evaluation, rubric, scale, grades)
        }

    private val classDetails = combine(schoolClass, storedEvaluations, isClassDeleted) { stored, evaluations, isDeleted ->
        ClassDetails(
            schoolClass = stored,
            members = membersOf(stored).map { StudentWithClasses(it, persistentListOf()) }.toImmutableList(),
            evaluations = evaluations.map { ClassEvaluation(it, "Oral exam", completedCount = 0) }.toImmutableList(),
        ).takeUnless { isDeleted }
    }

    private val classes = combine(schoolClass, isClassDeleted, otherClasses) { stored, isDeleted, others ->
        val summary = ClassSummary(stored, membersOf(stored).toImmutableList(), 1)
        (listOf(summary).filterNot { isDeleted } + others.map { ClassSummary(it, persistentListOf(), 0) }).toImmutableList()
    }

    private val allProgress = combine(storedEvaluations, rubrics) { evaluations, rubrics ->
        val archived = Evaluation(id = "old", rubricId = RUBRIC_ID, name = "Last year", classId = "c0", className = "8b")
        val rubricName = rubrics.firstOrNull { it.id == RUBRIC_ID }?.name
        (listOf(archived).filter { hasArchivedEvaluation } + evaluations).map { evaluation ->
            EvaluationProgress(
                evaluation = evaluation,
                rubricName = rubricName,
                isClassArchived = evaluation == archived,
                studentCount = evaluation.students.size,
                doneCount = 0,
                hasGrades = false,
                nextStudentId = evaluation.students.firstOrNull()?.student?.id,
            )
        }.toImmutableList()
    }

    private fun create(evaluation: Evaluation): Option<String> {
        evaluations.update { it + (NEW_EVALUATION_ID to evaluation.name) }
        return Some(NEW_EVALUATION_ID)
    }

    /**
     * Like the real one: a rubric that is not stored is inserted, a removed criterion takes its grades along, and Undo
     * brings them back unchanged.
     */
    private suspend fun save(rubric: Rubric, restoreGrades: List<CriterionGrade>): Option<EditedRubricSave> {
        savedRubrics += rubric
        slowSave?.await()
        if (failsToSave) return None
        rubrics.update { stored ->
            if (stored.none { it.id == rubric.id }) return@update (stored + rubric).toImmutableList()
            stored.map { if (it.id == rubric.id) rubric else it }.toImmutableList()
        }
        val (kept, removed) = grades.value.partition { it.criterionId in rubric.leafCriterionIds }
        grades.value = restoreGrades.filter { it.criterionId in rubric.leafCriterionIds }.fold(kept) { stored, grade -> stored.with(grade) }
        return Some(EditedRubricSave(removed = removed.toImmutableList(), notRestored = persistentListOf()))
    }

    /** Refuses like the real one; every evaluation here uses [RUBRIC_ID]. */
    private suspend fun delete(rubricId: String): Either<DeleteRubricError, Unit> {
        slowSave?.await()
        val evaluationCount = if (rubricId == RUBRIC_ID) evaluations.value.size else 0
        return when {
            failsToSave -> DeleteRubricError.WriteFailed.left()
            evaluationCount > 0 -> DeleteRubricError.UsedByEvaluations(evaluationCount).left()
            else -> rubrics.update { stored -> stored.filterNot { it.id == rubricId }.toImmutableList() }.right()
        }
    }

    private fun combine(base: Rubric, edited: Rubric, beforeTyping: Rubric): Option<CombinedRubric> {
        val stored = rubrics.value.firstOrNull { it.id == base.id } ?: return None
        val merged = RubricThreeWayMerge.merge(beforeTyping, edited, stored, gradeScales.value)
        return Some(CombinedRubric(stored, merged, RubricMergeReport.of(base, edited, stored, merged, gradeScales.value)))
    }

    private suspend fun create(rubric: Rubric): Option<String> {
        createdRubrics += rubric
        slowSave?.await()
        if (failsToSave) return None
        rubrics.update { (it + rubric.copy(id = NEW_RUBRIC_ID)).toImmutableList() }
        return Some(NEW_RUBRIC_ID)
    }

    private fun grade(grade: CriterionGrade): Option<Unit> {
        if (failsToSave) return None
        return Some(grades.update { it.with(grade) })
    }

    /** One grade per evaluation, student and criterion: a new one replaces it. */
    private fun List<CriterionGrade>.with(grade: CriterionGrade) = filterNot {
        it.evaluationId == grade.evaluationId && it.studentId == grade.studentId && it.criterionId == grade.criterionId
    } + grade

    private fun gradeCount(criterionIds: List<String>): Flow<CriterionGradeCount> = grades.map { stored ->
        val counted = stored.filter { it.criterionId in criterionIds }
        CriterionGradeCount(
            gradeCount = counted.size,
            studentCount = counted.distinctBy { it.evaluationId to it.studentId }.size,
            evaluationCount = counted.distinctBy { it.evaluationId }.size,
        )
    }

    /** As far as the windows need it: the results as the evaluation page has them, but no level names. */
    private suspend fun gradesOf(ids: ImmutableList<String>): ImmutableList<EvaluationGrades> =
        ids.mapNotNull { results(it).first() }.map { results ->
            EvaluationGrades(
                evaluationId = results.evaluation.id,
                evaluationName = results.evaluation.name,
                className = results.evaluation.className,
                criteria = persistentListOf(GradedCriterion("Fluency", mainName = null)),
                students = results.evaluation.students.zip(results.studentResults) { rosterStudent, (_, _, result) ->
                    StudentGrades(
                        rosterStudent = rosterStudent,
                        levelNames = persistentListOf(null),
                        percentage = result.finalPercentage.takeIf { result.isFinal },
                        gradeName = result.finalGrade?.namedGrade?.takeIf { result.isFinal },
                    )
                }.toImmutableList(),
                gradeScale = results.gradeScale,
            )
        }.toImmutableList()

    private object PlainFormatter : SheetTableFormatter {
        fun textOf(table: SheetTable) = (listOf(table.header) + table.rows).joinToString("\n") { row ->
            row.joinToString("|") { it.text }
        }

        override fun html(table: SheetTable, decimalSeparator: Char) = textOf(table)

        override fun tsv(table: SheetTable, decimalSeparator: Char) = textOf(table)
    }

    /** Writes the cells as text, so that a test reads what went into a file. */
    private object PlainWorkbooks : WorkbookWriter {
        override fun write(table: SheetTable, name: String) =
            ExportFile("$name.xlsx", "application/x-test", PlainFormatter.textOf(table).encodeToByteArray())
    }

    private val export = module {
        single { GetEvaluationGradesUseCase { ids -> gradesOf(ids).right() } }
        single<SheetTableFormatter> { PlainFormatter }
        single<WorkbookWriter> { PlainWorkbooks }
        single<ExportFileSaver> {
            object : ExportFileSaver {
                override suspend fun save(file: ExportFile): ExportSaveResult {
                    savedFiles += file
                    return ExportSaveResult.Saved(SavedPlace.Chosen)
                }
            }
        }
        single<TableClipboardExporter> {
            object : TableClipboardExporter {
                override suspend fun copyTableToClipboard(html: String, plainText: String) = true
            }
        }
    }

    private val storedData = module {
        single { SharingAvailability(isAvailable = false) }
        single { snackbarHostState }
        single<DispatcherProvider> { MainDispatchers }
        single { GradeScalesScreenEntry { _, _, _, _, _ -> } }
        single { CalculatorScreenEntry { _, _ -> } }
        single { WeightedCalculatorScreenEntry { _, _ -> } }
        single { ImporterScreenEntry { _, _, _, _, _, _, _ -> } }
        single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
        single { ShowTextSnackbarUseCase { message, _ -> shownMessages += message } }

        single { GetClassUseCase { classDetails } }
        single { GetClassesUseCase { classes } }
        single {
            GetStudentsUseCase {
                flowOf(
                    students.map {
                        StudentWithClasses(it, persistentListOf(ClassRef(CLASS_ID, schoolClass.value.name, archived = false)))
                    }.toImmutableList(),
                )
            }
        }
        single { GetStudentDetailsUseCase { flowOf(null) } }
        single { RenameStudentUseCase { _, _ -> None } }
        single { DeleteStudentUseCase { _, _ -> error("not used") } }
        single { RestoreStudentUseCase { None } }
        single { RenameClassUseCase { _, name -> Some(schoolClass.update { it.copy(name = name) }) } }
        single { AddClassMembersUseCase { _, _, _ -> None } }
        single { UndoAddClassMembersUseCase { None } }
        single { RemoveClassMemberUseCase { _, _ -> RemoveClassMemberError.NotMember.left() } }
        single { RestoreClassMemberUseCase { None } }
        single { CreateClassUseCase { _, _ -> None } }
        single { DeleteClassUseCase { error("not used") } }
        single { SetClassArchivedUseCase { _, _ -> None } }

        single { GetEvaluationUseCase { id -> storedEvaluations.map { stored -> stored.firstOrNull { it.id == id } } } }
        single { GetEvaluationResultsUseCase(::results) }
        single { GetEvaluationProgressUseCase { allProgress } }
        single { GetRubricUseCase(::rubric) }
        single { GetRubricsUseCase { rubrics } }
        single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
        single { GetAllGradeScalesUseCase { gradeScales } }
        single { GetLastSelectedGradeScaleIdUseCase { lastSelectedScaleId } }
        single {
            GetRubricUsageUseCase {
                combine(evaluations, grades) { evaluations, grades ->
                    RubricUsage(
                        gradedEvaluationCount = grades.distinctBy { it.evaluationId }.size,
                        gradedStudentCount = grades.distinctBy { it.evaluationId to it.studentId }.size,
                        totalEvaluationCount = evaluations.size,
                    )
                }
            }
        }
        single { GetCriteriaGradeCountUseCase(::gradeCount) }
        single { SaveEditedRubricUseCase { _, rubric, restore -> save(rubric, restore) } }
        single { CombineWithStoredRubricUseCase(::combine) }
        single { DeleteRubricUseCase(::delete) }
        single { DuplicateRubricUseCase { _, _ -> None } }
        single { CanRestoreDeletedScaleUseCase { flowOf(false) } }
        single { RestoreDeletedScaleUseCase { _, _ -> RestoreScaleError.NothingToRestore.left() } }
        single { UpsertRubricUseCase { rubric, _ -> create(rubric) } }
        single { UpsertEvaluationUseCase { create(it) } }
        single { RenameEvaluationUseCase { _, _ -> None } }
        single { DeleteEvaluationUseCase { id -> Some(evaluations.update { it - id }) } }
        single { SetCriterionGradeUseCase(::grade) }
        single { ClearCriterionGradeUseCase { _, _, _ -> None } }
        single { GetGradingAutoAdvanceUseCase { flowOf(true) } }
        single { SetGradingAutoAdvanceUseCase { Some(Unit) } }
        single { GetGradingAxesSwappedUseCase { flowOf(false) } }
        single { SetGradingAxesSwappedUseCase { Some(Unit) } }
    }

    val modules = listOf(classesFeatureModule, rubricFeatureModule, exportFeatureModule, storedData, export)

    companion object {
        const val RUBRIC_ID = "r1"
        const val NEW_RUBRIC_ID = "r2"
        const val CLASS_ID = "c1"
        const val EVALUATION_ID = "e1"
        const val NEW_EVALUATION_ID = "e2"
        const val EVALUATION_NAME = "Term 1 oral"
    }
}
