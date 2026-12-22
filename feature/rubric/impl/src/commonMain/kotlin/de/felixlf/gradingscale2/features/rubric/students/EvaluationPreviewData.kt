package de.felixlf.gradingscale2.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.PointedGrade
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Board 03's class 9b (Anna 87.7 % · 2, Jonas 74.2 % · 3, Lena 3 of 6 graded, the rest not started) for previews. */
internal object EvaluationPreviewData {
    private const val FULL_CLASS_SIZE = 28

    const val LONG_CLASS_NAME = "Spanish as a second foreign language, group 2"

    private fun germanGrade(name: String, percentage: Double) =
        PointedGrade(Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-$name"), 100.0)

    val students: ImmutableList<StudentStatusItem> = persistentListOf(
        StudentStatusItem("s1", "Anna Becker", StudentGradingStatus.Complete(0.877, germanGrade("2", 0.81))),
        StudentStatusItem("s2", "Jonas Weber", StudentGradingStatus.Complete(0.742, germanGrade("3", 0.67))),
        StudentStatusItem("s3", "Lena Hoffmann", StudentGradingStatus.InProgress(gradedCount = 3, totalCount = 6)),
        StudentStatusItem("s4", "Paul Schneider", StudentGradingStatus.NotStarted),
        StudentStatusItem("s5", "Mia Koch", StudentGradingStatus.NotStarted),
        StudentStatusItem("s6", "Emre Yilmaz", StudentGradingStatus.NotStarted),
    )

    /**
     * Every row state once: complete, complete just below a threshold (0.80999 → "80.99%" · 3, cut, not rounded),
     * in progress, not started, name missing, unknown status.
     */
    val previewRows: ImmutableList<StudentStatusItem> = persistentListOf(
        students[0],
        StudentStatusItem("s9", "Jonas Weber", StudentGradingStatus.Complete(0.80999, germanGrade("3", 0.67))),
        students[2],
        students[3],
        StudentStatusItem("s7", "", StudentGradingStatus.NotStarted),
        StudentStatusItem("s8", "Maximilian Alexander von Hohenstein-Liebenfels", null),
    )

    /** A real class size, with the longest names and one missing. */
    val fullClass: ImmutableList<StudentStatusItem> = List(FULL_CLASS_SIZE) { index ->
        previewRows[index % previewRows.size].copy(studentId = "full-$index")
    }.toImmutableList()

    fun evaluation(
        name: String = "Spanish oral exam",
        className: String = "9b",
        students: ImmutableList<StudentStatusItem> = this.students,
    ) = EvaluationUIState(
        isLoading = false,
        evaluationId = "e1",
        name = name,
        classId = "class-9b",
        className = className,
        students = students,
    )

    val evaluationMissing = EvaluationUIState(isLoading = false, isMissing = true)

    val listItems: ImmutableList<EvaluationListItem> = persistentListOf(
        EvaluationListItem("e1", "Spanish oral exam", "9b", studentCount = 6, doneCount = 2, firstStudentId = "s1"),
        EvaluationListItem("e2", "", "9c", studentCount = 0, doneCount = 0, firstStudentId = null),
        EvaluationListItem("e3", "Presentation, second term", "", studentCount = 1, doneCount = 1, firstStudentId = "s9"),
        EvaluationListItem("e4", "Oral exam retake", "10a", studentCount = 4, doneCount = null, firstStudentId = "s10"),
    )

    fun list(items: ImmutableList<EvaluationListItem> = listItems) =
        EvaluationListUIState(isLoading = false, rubricName = "Oral exam, year 9", items = items)

    val listMissing = EvaluationListUIState(isLoading = false, isMissing = true)
}
