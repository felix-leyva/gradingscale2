package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResultsBuilder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Who is listed, in which order and with which result: the same rules as the evaluation page of the app. */
internal object GradesCsvLines {
    fun of(
        evaluations: ImmutableList<Evaluation>,
        rubrics: ImmutableList<Rubric>,
        gradeScales: ImmutableList<GradeScale>,
        grades: ImmutableList<CriterionGrade>,
    ): List<GradesCsvLine> {
        val rubricsById = rubrics.associateBy { it.id }
        val gradeScalesById = gradeScales.associateBy { it.id }
        val gradesByEvaluation = grades.groupBy { it.evaluationId }
        return evaluations.flatMap { evaluation ->
            val rubric = rubricsById[evaluation.rubricId]
            linesOf(
                evaluation = evaluation,
                rubric = rubric,
                gradeScale = gradeScalesById[rubric?.gradeScaleId],
                grades = gradesByEvaluation[evaluation.id].orEmpty().toImmutableList(),
            )
        }
    }

    private fun linesOf(
        evaluation: Evaluation,
        rubric: Rubric?,
        gradeScale: GradeScale?,
        grades: ImmutableList<CriterionGrade>,
    ): List<GradesCsvLine> {
        val results = EvaluationResultsBuilder.build(evaluation, rubric, gradeScale, grades)
        val resultsByStudent = results?.studentResults.orEmpty().associate { it.student.id to it.result }
        return RosterOrder.of(evaluation.students, results?.gradedStudentIds).map { rosterStudent ->
            GradesCsvLine(
                evaluation = evaluation,
                rubric = rubric,
                rosterStudent = rosterStudent,
                result = resultsByStudent[rosterStudent.student.id],
            )
        }
    }
}
