package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.StudentInitials
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.rubric.QuickAddAction
import de.felixlf.gradingscale2.entities.rubric.StudentNameMatcher
import kotlinx.collections.immutable.toImmutableList

/** Suggestions and the hint from the domain matcher, so the hint and the Enter key can never disagree. */
internal object QuickAddStateBuilder {
    private const val CLASS_SEPARATOR = " · "

    fun of(
        query: String,
        schoolClass: SchoolClass,
        students: List<StudentWithClasses>,
        clearCount: Int = 0,
    ): QuickAddState {
        val allStudents = students.toImmutableList()
        return QuickAddState(
            query = query,
            suggestions = StudentNameMatcher.suggestions(query, schoolClass, allStudents)
                .map { suggestionOf(it, schoolClass.id) }
                .toImmutableList(),
            hint = hintOf(StudentNameMatcher.enterAction(query, schoolClass, allStudents), schoolClass.name),
            clearCount = clearCount,
        )
    }

    private fun suggestionOf(student: StudentWithClasses, classId: String): SuggestionItem = SuggestionItem(
        studentId = student.student.id,
        name = student.student.name,
        initials = StudentInitials.of(student.student.name),
        classesText = student.otherActiveClasses(classId).takeIf { it.isNotEmpty() }?.joinToString(CLASS_SEPARATOR) { it.name },
    )

    private fun hintOf(action: QuickAddAction, className: String): QuickAddHint = when (action) {
        QuickAddAction.Blank -> QuickAddHint.Idle
        is QuickAddAction.AlreadyInClass -> QuickAddHint.AlreadyInClass(className)
        is QuickAddAction.AddExisting -> QuickAddHint.AddsExisting(action.student.student.name)
        is QuickAddAction.AddNew -> QuickAddHint.AddsNew
    }
}
