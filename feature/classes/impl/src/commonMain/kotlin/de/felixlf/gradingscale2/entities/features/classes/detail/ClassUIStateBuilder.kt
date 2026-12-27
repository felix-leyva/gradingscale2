package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsStateBuilder
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOptions
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.common.StudentInitials
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import kotlinx.collections.immutable.toImmutableList

/** Pure mapping of the stored class and the UIModel's own state to the screen state. */
internal object ClassUIStateBuilder {
    private const val CLASS_SEPARATOR = ", "

    fun of(stored: ClassStored, local: ClassLocalState, saveStatus: NameSaveStatus): ClassUIState = when (stored) {
        ClassStored.Loading -> ClassUIState.Loading
        // A stored value of the previous id (Load just switched) is treated as loading, never shown.
        is ClassStored.Missing -> if (stored.classId == local.classId) missing(stored.classId) else ClassUIState.Loading
        is ClassStored.Found -> if (stored.classId == local.classId) found(stored, local, saveStatus) else ClassUIState.Loading
    }

    private fun missing(classId: String) = ClassUIState(isLoading = false, isMissing = true, classId = classId)

    private fun found(stored: ClassStored.Found, local: ClassLocalState, saveStatus: NameSaveStatus): ClassUIState {
        val schoolClass = stored.details.schoolClass
        val name = local.nameDraft?.name ?: schoolClass.name
        return ClassUIState(
            isLoading = false,
            classId = schoolClass.id,
            name = name,
            isArchived = schoolClass.archived,
            saveStatus = saveStatus,
            members = stored.details.members.map { memberOf(it, schoolClass.id) }.toImmutableList(),
            evaluations = stored.details.evaluations.map(::evaluationOf).toImmutableList(),
            quickAdd = QuickAddStateBuilder.of(local.quickQuery, schoolClass, stored.students, local.quickQueryClears),
            copySources = CopySourceOptions.of(stored.classes),
            isBusy = local.isBusy,
            addStudents = AddStudentsStateBuilder.of(schoolClass, stored.students, stored.classes, name, local.addStudents),
        )
    }

    private fun memberOf(member: StudentWithClasses, classId: String): ClassMemberItem = ClassMemberItem(
        studentId = member.student.id,
        name = member.student.name,
        initials = StudentInitials.of(member.student.name),
        alsoInText = member.otherActiveClasses(classId).takeIf { it.isNotEmpty() }?.joinToString(CLASS_SEPARATOR) { it.name },
    )

    private fun evaluationOf(evaluation: ClassEvaluation): ClassEvaluationItem = ClassEvaluationItem(
        evaluationId = evaluation.evaluation.id,
        name = evaluation.evaluation.name,
        rubricName = evaluation.rubricName,
        completedCount = evaluation.completedCount,
        rosterCount = evaluation.rosterCount,
    )
}
