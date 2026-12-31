package de.felixlf.gradingscale2.features.classes.components

import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.entities.features.classes.students.DeleteConfirmation
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.entities.features.classes.students.StudentClassChip
import de.felixlf.gradingscale2.entities.features.classes.students.StudentEvaluationItem
import de.felixlf.gradingscale2.entities.features.classes.students.StudentRowItem
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.PointedGrade
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The canvas students (boards 58, 59, 65): 14 students, Lena Hoffmann with her three evaluations. Previews only. */
internal object StudentsPreviewData {
    private val roster = listOf(
        StudentRowItem("anna", "Anna Becker", "AB", "9b · Spanish club", isSelected = false),
        StudentRowItem("clara", "Clara Neumann", "CN", "9a · Spanish club", isSelected = false),
        StudentRowItem("david", "David Fischer", "DF", "9a", isSelected = false),
        StudentRowItem("ella", "Ella Wagner", "EW", "9a", isSelected = false),
        StudentRowItem("emre", "Emre Yilmaz", "EY", "9b", isSelected = false),
        StudentRowItem("finn", "Finn Schulz", "FS", "9a", isSelected = false),
        StudentRowItem("hannah", "Hannah Braun", "HB", "9a", isSelected = false),
        StudentRowItem("jonas", "Jonas Weber", "JW", "9b", isSelected = false),
        StudentRowItem("lena", "Lena Hoffmann", "LH", "9b · Spanish club", isSelected = false),
        StudentRowItem("luca", "Luca Richter", "LR", "9a", isSelected = false),
        StudentRowItem("mia", "Mia Koch", "MK", "9b", isSelected = false),
        StudentRowItem("paul", "Paul Schneider", "PS", "9b", isSelected = false),
        StudentRowItem("sofia", "Sofia Wolf", "SW", "9a · Spanish club", isSelected = false),
        StudentRowItem("tim", "Tim Krüger", "TK", "Spanish club", isSelected = false),
    )

    private fun rows(selectedId: String?) = roster.map { it.copy(isSelected = it.studentId == selectedId) }.toPersistentList()

    private fun grade(name: String, percentage: Double) =
        PointedGrade(Grade(namedGrade = name, percentage = percentage, nameOfScale = "Preview", uuid = name), points = 0.0)

    val lena = SelectedStudentState(
        studentId = "lena",
        name = "Lena Hoffmann",
        saveStatus = NameSaveStatus.Saved,
        classes = persistentListOf(StudentClassChip("9b", "9b"), StudentClassChip("club", "Spanish club")),
        addToOptions = persistentListOf(StudentClassChip("9a", "9a")),
        evaluations = persistentListOf(
            StudentEvaluationItem(
                "e1",
                "Spanish oral exam",
                "9b",
                "Oral exam, year 9",
                StudentGradingStatus.Complete(0.84, grade("2", 0.8)),
                percentText = "84",
            ),
            StudentEvaluationItem("e2", "Vocabulary test", "9b", "Vocabulary, year 9", StudentGradingStatus.NotStarted, percentText = null),
            StudentEvaluationItem(
                "e3",
                "Final oral exam",
                "8b · 2025/26",
                "Oral exam, year 8",
                StudentGradingStatus.Complete(0.785, grade("3", 0.65)),
                percentText = "78.5",
            ),
        ),
        gradedEvaluationCount = 2,
    )

    val unreadableEvaluations = persistentListOf(
        StudentEvaluationItem(
            "e6",
            "Oral exam retake",
            "9b",
            "Oral exam, year 9",
            StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 3, totalCount = 6),
            percentText = null,
        ),
        StudentEvaluationItem(
            "e7",
            "Vocabulary test",
            "9b",
            "Vocabulary, year 9",
            StudentGradingStatus.Unreadable(unreadableCount = 2, gradedCount = 0, totalCount = 6),
            percentText = null,
        ),
    )

    /** Board 65's spec §7 question: Lena has grades in 2 evaluations. */
    val lenaConfirm = lena.copy(deleteConfirmation = DeleteConfirmation("Lena Hoffmann", persistentListOf("9b", "Spanish club"), 2))

    /** A student in no class, without grades or evaluations: every active class can be added. */
    val ninaNoClass = SelectedStudentState(
        studentId = "nina",
        name = "Nina Lang",
        saveStatus = NameSaveStatus.Saved,
        classes = persistentListOf(),
        addToOptions = persistentListOf(
            StudentClassChip("9a", "9a"),
            StudentClassChip("9b", "9b"),
            StudentClassChip("club", "Spanish club"),
        ),
        evaluations = persistentListOf(),
        gradedEvaluationCount = 0,
    )

    /** Graded but in no class (e.g. after the class was deleted): the "keep the student" wording. */
    val noClassConfirm = ninaNoClass.copy(
        evaluations = persistentListOf(
            StudentEvaluationItem(
                "e4",
                "Final oral exam",
                "8b · 2025/26",
                null,
                StudentGradingStatus.InProgress(3, 6),
                percentText = null,
            ),
        ),
        gradedEvaluationCount = 1,
        deleteConfirmation = DeleteConfirmation("Nina Lang", persistentListOf(), 1),
    )

    /** Blank name, in every class, a rubric without result. */
    val blankEveryClass = lena.copy(
        name = "",
        saveStatus = NameSaveStatus.Failed,
        classes = persistentListOf(StudentClassChip("9a", "9a"), StudentClassChip("9b", "9b"), StudentClassChip("club", "Spanish club")),
        addToOptions = persistentListOf(),
        evaluations = persistentListOf(StudentEvaluationItem("e5", "Spanish oral exam", "9b", null, null, percentText = null)),
    )

    val allStudents = AllStudentsUIState(isLoading = false, rows = rows(selectedId = null), totalCount = 14, activeClassCount = 3)

    val lenaOpen = allStudents.copy(rows = rows(selectedId = "lena"), selectedStudentId = "lena", selected = lena)

    val lenaConfirmOpen = lenaOpen.copy(selected = lenaConfirm)

    /** Nina Lang is in no class (her class was deleted): her row reads "No class", her sheet "In no class". */
    private val rowsWithNina = (roster + StudentRowItem("nina", "Nina Lang", "NL", null, isSelected = true))
        .sortedBy { it.name }
        .toPersistentList()

    val ninaOpen = allStudents.copy(rows = rowsWithNina, totalCount = 15, selectedStudentId = "nina", selected = ninaNoClass)

    val ninaConfirmOpen = ninaOpen.copy(selected = noClassConfirm)

    /** Details of the selected id are still loading: the panel shows a progress mark, never the previous student. */
    val loadingStudent = allStudents.copy(rows = rows(selectedId = "jonas"), selectedStudentId = "jonas")

    /** Lena was just deleted (board 58 after Delete): 13 rows, her Undo snackbar shows. */
    val afterDelete = allStudents.copy(
        rows = rows(selectedId = null).filterNot { it.studentId == "lena" }.toPersistentList(),
        totalCount = 13,
    )

    val noMatch = allStudents.copy(rows = persistentListOf(), query = "Zoe")

    val searchLe = allStudents.copy(rows = rows(selectedId = null).filter { "le" in it.name.lowercase() }.toPersistentList(), query = "le")

    val noStudents = AllStudentsUIState(isLoading = false, activeClassCount = 0)
}
