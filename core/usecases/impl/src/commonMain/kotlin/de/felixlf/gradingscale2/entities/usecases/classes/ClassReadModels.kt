package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Pure read-model builders for the class use cases, so counts and joins are tested without flows. */
internal object ClassReadModels {
    fun summaries(
        classes: ImmutableList<SchoolClass>,
        students: ImmutableList<Student>,
        evaluations: ImmutableList<Evaluation>,
    ): ImmutableList<ClassSummary> {
        val evaluationCounts = evaluations.groupingBy { it.classId }.eachCount()
        return StudentClassIndex.sortedClasses(classes).map { schoolClass ->
            ClassSummary(
                schoolClass = schoolClass,
                students = StudentClassIndex.sortedStudents(studentsOf(schoolClass, students)),
                evaluationCount = evaluationCounts[schoolClass.id] ?: 0,
            )
        }.toImmutableList()
    }

    fun members(
        schoolClass: SchoolClass,
        students: ImmutableList<Student>,
        classes: ImmutableList<SchoolClass>,
    ): ImmutableList<StudentWithClasses> = StudentClassIndex.studentsWithClasses(studentsOf(schoolClass, students), classes)

    /**
     * Completed = roster students whose status is Complete; null without results, so no wrong "0 of 6" (OQ-8). The roster
     * counts what the evaluation lists.
     */
    fun classEvaluation(evaluation: Evaluation, rubrics: ImmutableList<Rubric>, results: EvaluationResults?): ClassEvaluation =
        ClassEvaluation(
            evaluation = evaluation,
            rubricName = rubricName(rubrics, evaluation.rubricId),
            completedCount = results?.studentResults?.count { StudentGradingStatus.of(it.result) is StudentGradingStatus.Complete },
            rosterCount = RosterOrder.of(evaluation.students, results?.gradedStudentIds).size,
        )

    /** Evaluations whose roster lists the student: leavers (leftClass) and archived classes included (§5.2, §5.5). */
    fun evaluationsOfStudent(evaluations: ImmutableList<Evaluation>, studentId: String): ImmutableList<Evaluation> =
        evaluations.filter { evaluation -> evaluation.students.any { it.student.id == studentId } }.toImmutableList()

    /** [studentGrades] are the stored grades of this student in [evaluation], so hasGrades matches the delete count. */
    fun studentEvaluation(
        evaluation: Evaluation,
        studentId: String,
        rubrics: ImmutableList<Rubric>,
        results: EvaluationResults?,
        studentGrades: ImmutableList<CriterionGrade>,
    ): StudentEvaluationSummary =
        StudentEvaluationSummary(
            evaluationId = evaluation.id,
            evaluationName = evaluation.name,
            classId = evaluation.classId,
            className = evaluation.className,
            rubricName = rubricName(rubrics, evaluation.rubricId),
            leftClass = evaluation.students.any { it.student.id == studentId && it.leftClass },
            hasGrades = studentGrades.isNotEmpty(),
            status = results?.resultForStudent(studentId)?.let { StudentGradingStatus.of(it.result) },
        )

    /** Evaluations with at least one stored grade of the student: one rule for details, confirmation and undo. */
    fun gradedEvaluationCount(grades: ImmutableList<CriterionGrade>, studentId: String): Int =
        grades.filter { it.studentId == studentId }.map { it.evaluationId }.distinct().size

    /** In the order of [students] (oldest first), not of joining, so exact namesakes are listed alike on every screen. */
    private fun studentsOf(schoolClass: SchoolClass, students: ImmutableList<Student>): ImmutableList<Student> {
        val memberIds = schoolClass.studentIds.toSet()
        return students.filter { it.id in memberIds }.toImmutableList()
    }

    private fun rubricName(rubrics: ImmutableList<Rubric>, rubricId: String): String? = rubrics.firstOrNull { it.id == rubricId }?.name
}
