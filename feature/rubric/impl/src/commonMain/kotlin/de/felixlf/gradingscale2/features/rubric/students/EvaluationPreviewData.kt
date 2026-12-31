package de.felixlf.gradingscale2.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilter
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilterOption
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationGroup
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListSection
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.NextStudent
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.PointedGrade
import de.felixlf.gradingscale2.entities.rubric.NameOrder
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Board 03's class 9b (Anna 87.7 % · 2, Jonas 74.2 % · 3, Lena 3 of 6 graded, the rest not started), A–Z, for previews. */
internal object EvaluationPreviewData {
    private const val FULL_CLASS_SIZE = 28

    const val LONG_CLASS_NAME = "Spanish as a second foreign language, group 2"

    private fun germanGrade(name: String, percentage: Double) =
        PointedGrade(Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-$name"), 100.0)

    private fun student(id: String, name: String, status: StudentGradingStatus?) = StudentStatusItem(
        studentId = id,
        name = name,
        status = status,
        percentText = (status as? StudentGradingStatus.Complete)
            ?.let { CalculationStrategies.defaultRounding.percentText(it.percentage, GradingPreviewData.german) },
    )

    val students: ImmutableList<StudentStatusItem> = persistentListOf(
        student("s1", "Anna Becker", StudentGradingStatus.Complete(0.877, germanGrade("2", 0.81))),
        student("s6", "Emre Yilmaz", StudentGradingStatus.NotStarted),
        student("s2", "Jonas Weber", StudentGradingStatus.Complete(0.742, germanGrade("3", 0.67))),
        student("s3", "Lena Hoffmann", StudentGradingStatus.InProgress(gradedCount = 3, totalCount = 6)),
        student("s5", "Mia Koch", StudentGradingStatus.NotStarted),
        student("s4", "Paul Schneider", StudentGradingStatus.NotStarted),
    )

    /**
     * Every row state once: complete, complete just below a threshold (0.80999 → "80.99%" · 3, as "81%" would be the next grade),
     * in progress, not started, name missing, unknown status.
     */
    val previewRows: ImmutableList<StudentStatusItem> = persistentListOf(
        students[0],
        student("s9", "Jonas Weber", StudentGradingStatus.Complete(0.80999, germanGrade("3", 0.67))),
        students[3],
        students[5],
        student("s7", "", StudentGradingStatus.NotStarted),
        student("s8", "Maximilian Alexander von Hohenstein-Liebenfels", null),
    )

    /** Grades that cannot be read: one in a half-graded student, two in an otherwise ungraded one. */
    val unreadableRows: ImmutableList<StudentStatusItem> = persistentListOf(
        student("s10", "Nina Lang", StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 3, totalCount = 6)),
        student("s11", "Tim Krüger", StudentGradingStatus.Unreadable(unreadableCount = 2, gradedCount = 0, totalCount = 6)),
    )

    /** A real class size A–Z, with the longest names and missing ones. */
    val fullClass: ImmutableList<StudentStatusItem> = List(FULL_CLASS_SIZE) { index ->
        previewRows[index % previewRows.size].copy(studentId = "full-$index")
    }.sortedWith(compareBy(NameOrder) { it.name }).toImmutableList()

    fun evaluation(
        name: String = "Spanish oral exam",
        className: String = "9b",
        students: ImmutableList<StudentStatusItem> = this.students,
        rubricName: String? = "Oral exam, year 9",
    ) = EvaluationUIState(
        isLoading = false,
        evaluationId = "e1",
        name = name,
        classId = "class-9b",
        className = className,
        rubricName = rubricName,
        students = students,
    )

    /** Four members, then Jonas (complete) and a long name (in progress), who left the class. */
    fun withLeavers(className: String = "9b") = evaluation(
        className = className,
        students = (
            students.filterNot { it.studentId == "s2" || it.studentId == "s3" } +
                students[2].copy(hasLeftClass = true) +
                previewRows.last().copy(status = StudentGradingStatus.InProgress(gradedCount = 3, totalCount = 6), hasLeftClass = true)
            ).toImmutableList(),
    )

    val evaluationMissing = EvaluationUIState(isLoading = false, isMissing = true)

    /** Every student finished. */
    val allDone = evaluation(students = persistentListOf(students[0], students[2]))

    /** The grading scale is gone. */
    val unavailable = evaluation(students = students.map { it.copy(status = null) }.toImmutableList())

    private fun item(id: String, name: String, className: String, group: EvaluationGroup, students: Int, done: Int?, next: String?) =
        EvaluationListItem(
            id = id,
            name = name,
            className = className,
            rubricName = if (group == EvaluationGroup.Done) "Vocabulary" else "Oral exam",
            group = group,
            studentCount = students,
            doneCount = done,
            nextStudent = next?.let { NextStudent("next-$id", it) },
        )

    /** Every row once; "Oral exam retake" has unknown progress. */
    val listSections: ImmutableList<EvaluationListSection> = persistentListOf(
        EvaluationListSection(
            EvaluationGroup.InProgress,
            persistentListOf(
                item("e1", "Term 1 oral", "9b", EvaluationGroup.InProgress, students = 11, done = 4, next = "Jonas Weber"),
                item("e4", "Oral exam retake", "10a", EvaluationGroup.InProgress, students = 4, done = null, next = null),
            ),
        ),
        EvaluationListSection(
            EvaluationGroup.NotStarted,
            persistentListOf(
                item("e5", "Term 1 oral", "9a", EvaluationGroup.NotStarted, students = 7, done = 0, next = "Clara Neumann"),
                item(
                    "e6",
                    "Presentation of the reading project, second term",
                    LONG_CLASS_NAME,
                    EvaluationGroup.NotStarted,
                    students = 1,
                    done = 0,
                    next = "Mia Koch",
                ),
                item("e2", "", "9c", EvaluationGroup.NotStarted, students = 0, done = 0, next = null),
            ),
        ),
        EvaluationListSection(
            EvaluationGroup.Done,
            persistentListOf(item("e3", "Vocabulary test", "9b", EvaluationGroup.Done, students = 11, done = 11, next = null)),
        ),
    )

    private fun filterOptions(selected: Int, hasArchived: Boolean, classNames: List<String>): ImmutableList<EvaluationFilterOption> =
        (
            listOf(EvaluationFilterOption(EvaluationFilter.All)) +
                classNames.map { EvaluationFilterOption(EvaluationFilter.OfClass("class-$it"), it) } +
                if (hasArchived) listOf(EvaluationFilterOption(EvaluationFilter.Archived)) else emptyList()
            ).mapIndexed { index, option -> option.copy(isSelected = index == selected) }.toImmutableList()

    val manyFilterOptions: ImmutableList<EvaluationFilterOption> = filterOptions(
        selected = 0,
        hasArchived = true,
        classNames = listOf("5a", "5c", "6a", "6b", "7a", "7c", "8a", "9a", "9b", "9c", "10a", "", LONG_CLASS_NAME, "Spanish club"),
    )

    fun list(
        sections: ImmutableList<EvaluationListSection> = listSections,
        filterOptions: ImmutableList<EvaluationFilterOption> = filterOptions(0, hasArchived = false, listOf("9a", "9b", "9c", "10a")),
    ) = EvaluationListUIState(isLoading = false, sections = sections, filterOptions = filterOptions, hasUsableRubric = true)

    val listEmpty = EvaluationListUIState(isLoading = false, hasUsableRubric = true)

    val listWithoutRubric = EvaluationListUIState(isLoading = false)

    val listOnlyArchived = list(persistentListOf(), filterOptions(0, hasArchived = true, emptyList()))

    /** "Archived" is chosen. */
    val listArchived = list(persistentListOf(listSections.last()), filterOptions(3, hasArchived = true, listOf("9a", "9b")))
}
