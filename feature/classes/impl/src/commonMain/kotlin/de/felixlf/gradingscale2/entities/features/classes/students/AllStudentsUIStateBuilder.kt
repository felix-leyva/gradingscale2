package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.common.StudentInitials
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import de.felixlf.gradingscale2.entities.usecases.classes.StudentEvaluationSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Pure mapping of the stored students and the UIModel's own state to the screen state. */
internal object AllStudentsUIStateBuilder {
    private const val CLASS_SEPARATOR = " · "

    fun of(
        stored: AllStudentsStored?,
        local: AllStudentsLocalState,
        saveStatus: NameSaveStatus,
        rounding: ResultRounding,
    ): AllStudentsUIState {
        if (stored == null) return AllStudentsUIState.Loading
        val found = (stored.selected as? SelectedStudentStored.Found)?.takeIf { it.studentId == local.selectedId }
        // Found with null details = the selected student was deleted (elsewhere): nothing stays open.
        val selectedId = local.selectedId.takeUnless { found != null && found.details == null }
        val details = found?.details
        // A stored value of the previous student (Select just switched) is never shown: found is null then.
        return AllStudentsUIState(
            isLoading = false,
            rows = rowsOf(stored.students, local.query, selectedId),
            query = local.query,
            totalCount = stored.students.size,
            activeClassCount = stored.classes.count { !it.schoolClass.archived },
            selectedStudentId = selectedId,
            selected = details?.let { selectedOf(it, stored.classes, local, saveStatus, rounding) },
        )
    }

    private fun rowsOf(students: List<StudentWithClasses>, query: String, selectedId: String?): ImmutableList<StudentRowItem> {
        val needle = query.trim().lowercase()
        return students
            .filter { needle.isEmpty() || it.student.name.lowercase().contains(needle) }
            .map { student ->
                StudentRowItem(
                    studentId = student.student.id,
                    name = student.student.name,
                    initials = StudentInitials.of(student.student.name),
                    classesText = activeNames(student.classes).takeIf { it.isNotEmpty() }?.joinToString(CLASS_SEPARATOR),
                    isSelected = student.student.id == selectedId,
                )
            }.toImmutableList()
    }

    private fun selectedOf(
        details: StudentDetails,
        classes: List<ClassSummary>,
        local: AllStudentsLocalState,
        saveStatus: NameSaveStatus,
        rounding: ResultRounding,
    ): SelectedStudentState {
        val name = local.nameDraft?.name ?: details.student.name
        val chips = details.classes.filterNot { it.archived }.map { StudentClassChip(it.id, it.name) }.toImmutableList()
        val memberIds = details.classes.map { it.id }.toSet()
        return SelectedStudentState(
            studentId = details.student.id,
            name = name,
            saveStatus = saveStatus,
            classes = chips,
            addToOptions = classes
                .filter { !it.schoolClass.archived && it.schoolClass.id !in memberIds }
                .map { StudentClassChip(it.schoolClass.id, it.schoolClass.name) }
                .toImmutableList(),
            evaluations = details.evaluations.map { evaluationOf(it, rounding) }.toImmutableList(),
            gradedEvaluationCount = details.gradedEvaluationCount,
            deleteConfirmation = local.confirmCount?.let { count ->
                DeleteConfirmation(name, chips.map { it.name }.toImmutableList(), count)
            },
            isDeleting = local.isDeleting,
        )
    }

    private fun activeNames(classes: List<ClassRef>): List<String> = classes.filterNot { it.archived }.map { it.name }

    private fun evaluationOf(summary: StudentEvaluationSummary, rounding: ResultRounding) = StudentEvaluationItem(
        evaluationId = summary.evaluationId,
        name = summary.evaluationName,
        className = summary.className,
        rubricName = summary.rubricName,
        status = summary.status,
        percentText = (summary.status as? StudentGradingStatus.Complete)?.let { rounding.percentText(it.percentage, summary.gradeScale) },
    )
}
