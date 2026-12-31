package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import de.felixlf.gradingscale2.entities.usecases.classes.StudentEvaluationSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Student details on top of ClassesTestFixtures (Mia: 9b, Spanish club and archived 8b; Lena: no class). */
internal object StudentsTestFixtures {
    /** "2" from 81 %, "3" below: the real lookup, so a shown percentage and its grade are tested together. */
    val scale = GradeScale(
        id = "s",
        gradeScaleName = "Test",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "2", percentage = 0.81, nameOfScale = "Test", uuid = "g2"),
            Grade(namedGrade = "3", percentage = 0.0, nameOfScale = "Test", uuid = "g3"),
        ),
    )

    /** Complete with the grade RubricCalculator would resolve for [percentage]. */
    fun complete(percentage: Double): StudentGradingStatus.Complete =
        StudentGradingStatus.Complete(percentage, scale.gradeByPercentageOrNull(RubricCalculator.gradedPercentage(percentage)))

    fun summary(
        id: String,
        status: StudentGradingStatus?,
        className: String = "9b",
        rubricName: String? = "Oral exam, year 9",
        hasGrades: Boolean = status !is StudentGradingStatus.NotStarted,
    ) = StudentEvaluationSummary(
        evaluationId = id,
        evaluationName = "Evaluation $id",
        classId = className,
        className = className,
        rubricName = rubricName,
        leftClass = false,
        hasGrades = hasGrades,
        status = status,
        gradeScale = scale.takeIf { status != null },
    )

    fun details(student: Student, vararg evaluations: StudentEvaluationSummary): StudentDetails = StudentDetails(
        student = student,
        classes = ClassesTestFixtures.withClasses(student).classes,
        evaluations = evaluations.toList().toImmutableList(),
    )
}
