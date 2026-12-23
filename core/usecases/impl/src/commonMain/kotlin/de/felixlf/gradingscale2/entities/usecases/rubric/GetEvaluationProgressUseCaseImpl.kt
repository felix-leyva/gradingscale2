package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetEvaluationProgressUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val gradeScaleRepository: GradeScaleRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val schoolClassRepository: SchoolClassRepository,
    private val dispatcherProvider: DispatcherProvider,
) : GetEvaluationProgressUseCase {
    /** Off the main dispatcher: every written grade calculates all selected evaluations again. */
    override fun invoke(selection: EvaluationSelection): Flow<ImmutableList<EvaluationProgress>> =
        evaluationRepository.getAllEvaluations()
            .map { evaluations -> evaluations.filter { it.isIn(selection) }.toImmutableList() }
            .distinctUntilChanged()
            .flatMapLatest(::progressOf)
            .distinctUntilChanged()
            .flowOn(dispatcherProvider.io)

    private fun Evaluation.isIn(selection: EvaluationSelection): Boolean = when (selection) {
        EvaluationSelection.All -> true
        is EvaluationSelection.OfClass -> classId == selection.classId
        is EvaluationSelection.OfRubric -> rubricId == selection.rubricId
    }

    private fun progressOf(evaluations: ImmutableList<Evaluation>): Flow<ImmutableList<EvaluationProgress>> = combine(
        rubricRepository.rubrics,
        gradeScaleRepository.gradeScales,
        criterionGradeRepository.getGradesForEvaluations(evaluations.map { it.id }),
        archivedClassIds(),
    ) { rubrics, gradeScales, grades, archivedClassIds ->
        progressOf(evaluations, rubrics, gradeScales, grades, archivedClassIds)
    }

    private fun archivedClassIds(): Flow<Set<String>> =
        schoolClassRepository.getAllClasses()
            .map { classes -> classes.filter { it.archived }.map { it.id }.toSet() }
            .distinctUntilChanged()

    private fun progressOf(
        evaluations: ImmutableList<Evaluation>,
        rubrics: ImmutableList<Rubric>,
        gradeScales: ImmutableList<GradeScale>,
        grades: ImmutableList<CriterionGrade>,
        archivedClassIds: Set<String>,
    ): ImmutableList<EvaluationProgress> {
        val rubricsById = rubrics.associateBy { it.id }
        val gradeScalesById = gradeScales.associateBy { it.id }
        val gradesByEvaluation = grades.groupBy { it.evaluationId }
        return evaluations.map { evaluation ->
            val rubric = rubricsById[evaluation.rubricId]
            progressOf(
                evaluation = evaluation,
                rubric = rubric,
                gradeScale = gradeScalesById[rubric?.gradeScaleId],
                grades = gradesByEvaluation[evaluation.id].orEmpty().toImmutableList(),
                isClassArchived = evaluation.classId in archivedClassIds,
            )
        }.toImmutableList()
    }

    private fun progressOf(
        evaluation: Evaluation,
        rubric: Rubric?,
        gradeScale: GradeScale?,
        grades: ImmutableList<CriterionGrade>,
        isClassArchived: Boolean,
    ): EvaluationProgress {
        val results = EvaluationResultsBuilder.build(evaluation, rubric, gradeScale, grades)
        val doneStudentIds = results?.doneStudentIds()
        val listedStudents = RosterOrder.of(evaluation.students, results?.gradedStudentIds)
        return EvaluationProgress(
            evaluation = evaluation,
            rubricName = rubric?.name,
            isClassArchived = isClassArchived,
            studentCount = listedStudents.size,
            doneCount = doneStudentIds?.size,
            hasGrades = (results?.gradedStudentIds ?: grades).isNotEmpty(),
            nextStudentId = listedStudents.firstOrNull { it.student.id !in doneStudentIds.orEmpty() }?.student?.id,
        )
    }

    private fun EvaluationResults.doneStudentIds(): Set<String> =
        studentResults
            .filter { StudentGradingStatus.of(it.result) is StudentGradingStatus.Complete }
            .map { it.student.id }
            .toSet()
}
