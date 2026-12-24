package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCase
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
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.rubric.di.rubricFeatureModule
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.dsl.module

/**
 * The real modules of the classes and the rubric feature on one stored class with one evaluation. It lives longer than a
 * test process, as the database does.
 */
internal class EvaluationTestWorld(vararg studentNames: String) {
    private val students = studentNames.map { Student(id = it, name = it) }

    val schoolClass = MutableStateFlow(SchoolClass(id = CLASS_ID, name = "9b", studentIds = students.map { it.id }.toPersistentList()))

    private val rubric = Rubric(
        id = RUBRIC_ID,
        name = "Oral exam",
        gradeScaleId = TestGradeScales.first.id,
        criteria = persistentListOf(Criterion(id = "c1", name = "Fluency", weight = 1.0)),
    )

    private fun evaluationOf(stored: SchoolClass) = Evaluation(
        id = EVALUATION_ID,
        rubricId = rubric.id,
        name = EVALUATION_NAME,
        classId = stored.id,
        className = stored.name,
        students = membersOf(stored).map { RosterStudent(it) }.toPersistentList(),
    )

    private fun membersOf(stored: SchoolClass) = students.filter { it.id in stored.studentIds }

    private fun resultsOf(evaluation: Evaluation) = EvaluationResults(
        evaluation = evaluation,
        rubric = rubric,
        gradeScale = TestGradeScales.first,
        studentResults = evaluation.students.map {
            StudentEvaluationResult(
                it.student,
                persistentListOf(),
                RubricCalculator.calculate(rubric, TestGradeScales.first, persistentListOf()),
            )
        }.toImmutableList(),
    )

    private fun detailsOf(stored: SchoolClass) = ClassDetails(
        schoolClass = stored,
        members = membersOf(stored).map { StudentWithClasses(it, persistentListOf()) }.toImmutableList(),
        evaluations = persistentListOf(ClassEvaluation(evaluationOf(stored), rubric.name, completedCount = 0)),
    )

    /** One evaluation of an archived class, for the list only. */
    var hasArchivedEvaluation = false

    private fun allProgress(stored: SchoolClass) = listOfNotNull(
        progressOf(Evaluation(id = "old", rubricId = rubric.id, name = "Last year", classId = "c0", className = "8b"), isArchived = true)
            .takeIf { hasArchivedEvaluation },
        progressOf(evaluationOf(stored), isArchived = false),
    ).toImmutableList()

    private fun progressOf(evaluation: Evaluation, isArchived: Boolean) = EvaluationProgress(
        evaluation = evaluation,
        rubricName = rubric.name,
        isClassArchived = isArchived,
        studentCount = evaluation.students.size,
        doneCount = 0,
        hasGrades = false,
        nextStudentId = evaluation.students.firstOrNull()?.student?.id,
    )

    private val storedData = module {
        single { SnackbarHostState() }
        single<DispatcherProvider> { MainDispatchers }
        single { GradeScalesScreenEntry {} }
        single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
        single { ShowTextSnackbarUseCase { _, _ -> } }

        single { GetClassUseCase { schoolClass.map(::detailsOf) } }
        single { GetClassesUseCase { schoolClass.map { persistentListOf(ClassSummary(it, membersOf(it).toImmutableList(), 1)) } } }
        single { GetStudentsUseCase { flowOf(persistentListOf()) } }
        single { RenameClassUseCase { _, name -> Some(schoolClass.update { it.copy(name = name) }) } }
        single { AddClassMembersUseCase { _, _, _ -> None } }
        single { UndoAddClassMembersUseCase { None } }
        single { RemoveClassMemberUseCase { _, _ -> None } }
        single { RestoreClassMemberUseCase { None } }
        single { CreateClassUseCase { _, _ -> None } }
        single { DeleteClassUseCase { error("not used") } }
        single { SetClassArchivedUseCase { _, _ -> None } }
        single { RestoreClassUseCase { None } }

        single { GetEvaluationUseCase { schoolClass.map(::evaluationOf) } }
        single { GetEvaluationResultsUseCase { schoolClass.map { resultsOf(evaluationOf(it)) } } }
        single { GetEvaluationProgressUseCase { schoolClass.map(::allProgress) } }
        single { GetRubricUseCase { flowOf(rubric) } }
        single { GetRubricsUseCase { flowOf(persistentListOf(rubric)) } }
        single { UpsertEvaluationUseCase { Some(EVALUATION_ID) } }
        single { RenameEvaluationUseCase { _, _ -> None } }
        single { DeleteEvaluationUseCase { None } }
        single { SetCriterionGradeUseCase { None } }
        single { ClearCriterionGradeUseCase { _, _, _ -> None } }
        single { GetGradingAutoAdvanceUseCase { flowOf(true) } }
        single { SetGradingAutoAdvanceUseCase { Some(Unit) } }
        single { GetGradingAxesSwappedUseCase { flowOf(false) } }
        single { SetGradingAxesSwappedUseCase { Some(Unit) } }
    }

    val modules = listOf(classesFeatureModule, rubricFeatureModule, storedData)

    companion object {
        const val RUBRIC_ID = "r1"
        const val CLASS_ID = "c1"
        const val EVALUATION_ID = "e1"
        const val EVALUATION_NAME = "Term 1 oral"
    }
}
