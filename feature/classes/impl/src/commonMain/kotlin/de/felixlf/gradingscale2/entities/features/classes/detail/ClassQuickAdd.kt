package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.rubric.QuickAddAction
import de.felixlf.gradingscale2.entities.rubric.StudentNameMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The quick-add commands of one class (Enter, the new-student row, a suggestion), split out of ClassUIModelImpl. One add
 * at a time: AddClassMembers keeps duplicate names, so a fast double Enter must not create the student twice. Owns no
 * state: it reads and updates the UIModel's [local] state and runs on the UIModel's [scope].
 */
internal class ClassQuickAdd(
    private val scope: CoroutineScope,
    private val local: MutableStateFlow<ClassLocalState>,
    private val memberActions: ClassMemberActions,
) {
    /** Enter / IME Done: the Enter rule on the UIModel's own query. */
    fun submit(found: ClassStored.Found, className: String) = add(found, className, enterAction(found))

    /** "Add “So” as a new student": always a new student, never while a member has exactly that name. */
    fun addNew(found: ClassStored.Found, className: String) {
        val query = local.value.quickQuery.trim()
        if (query.isEmpty() || enterAction(found) is QuickAddAction.AlreadyInClass) return
        add(found, className, QuickAddAction.AddNew(query))
    }

    fun addSuggestion(found: ClassStored.Found, className: String, studentId: String) {
        val student = found.students.firstOrNull { it.student.id == studentId } ?: return
        add(found, className, QuickAddAction.AddExisting(student))
    }

    private fun enterAction(found: ClassStored.Found): QuickAddAction =
        StudentNameMatcher.enterAction(local.value.quickQuery, found.details.schoolClass, found.students)

    /** Clears the query only if it is still the one that was added, so text typed meanwhile is kept. */
    private fun add(found: ClassStored.Found, className: String, action: QuickAddAction) {
        if (local.value.isAdding || action is QuickAddAction.Blank || action is QuickAddAction.AlreadyInClass) return
        val submittedQuery = local.value.quickQuery
        val visit = local.value.visit
        local.update { it.copy(isAdding = true) }
        scope.launch {
            val isAdded = memberActions.add(found.classId, className, action)
            local.update { state ->
                // A Load meanwhile reset the state: the query and the flag of the new visit are not this add's.
                if (state.visit != visit) return@update state
                val clearsQuery = isAdded && submittedQuery.isNotEmpty() && state.quickQuery == submittedQuery
                if (!clearsQuery) return@update state.copy(isAdding = false)
                state.copy(quickQuery = "", quickQueryClears = state.quickQueryClears + 1, isAdding = false)
            }
        }
    }
}
