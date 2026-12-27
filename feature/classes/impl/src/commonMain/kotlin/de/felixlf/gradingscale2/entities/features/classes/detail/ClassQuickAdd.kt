package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.rubric.QuickAddAction
import de.felixlf.gradingscale2.entities.rubric.StudentNameMatcher
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The quick-add commands of one class (Enter, the new-student row, a suggestion), split out of ClassUIModelImpl. A write
 * takes a moment (web: about 0.4 s), so an accepted add clears the query at once and the next name can be typed; the
 * writes run one after another. AddClassMembers keeps duplicate names, so a name still being written to a class is not
 * added to it again. An accepted add is written even if the UIModel is cleared meanwhile: the empty field told the
 * teacher it was taken. Failed names are reported together once their class has no write left: one by one, a later
 * snackbar of the same burst would replace them. It reads and updates the UIModel's [local] state and runs on its
 * main-thread [scope], which also confines [pendingAdds] and [failedNames].
 */
internal class ClassQuickAdd(
    private val scope: CoroutineScope,
    private val local: MutableStateFlow<ClassLocalState>,
    private val memberActions: ClassMemberActions,
) {
    private val writes = Mutex()

    /** Not part of [local]: a Load resets that, and A → B → A must not add a name twice either. */
    private val pendingAdds = mutableSetOf<PendingAdd>()

    /** Failed and not yet reported, in the order they failed; a retry that succeeds meanwhile takes its name out. */
    private val failedNames = mutableMapOf<PendingAdd, String>()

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

    private fun add(found: ClassStored.Found, className: String, action: QuickAddAction) {
        val name = addedName(action) ?: return
        val pendingAdd = PendingAdd(found.classId, StudentNameMatcher.matchKey(name))
        if (!pendingAdds.add(pendingAdd)) return
        val submittedQuery = local.value.quickQuery
        val visit = local.value.visit
        clearQuery()
        scope.launch {
            withContext(NonCancellable) {
                val isAdded = writes.withLock { memberActions.add(found.classId, className, action) }
                pendingAdds -= pendingAdd
                if (isAdded) {
                    failedNames -= pendingAdd
                } else {
                    failedNames[pendingAdd] = name
                    restoreQuery(submittedQuery, visit)
                }
                reportFailedNames(found.classId, className)
            }
        }
    }

    /** [className] is that of the last write, the latest the teacher gave the class. */
    private fun reportFailedNames(classId: String, className: String) {
        if (pendingAdds.any { it.classId == classId }) return
        val failed = failedNames.filterKeys { it.classId == classId }
        if (failed.isEmpty()) return
        failedNames.keys.removeAll(failed.keys)
        memberActions.reportNotAdded(failed.values.toImmutableList(), className)
    }

    /** Null when [action] adds nobody. */
    private fun addedName(action: QuickAddAction): String? = when (action) {
        QuickAddAction.Blank, is QuickAddAction.AlreadyInClass -> null
        is QuickAddAction.AddExisting -> action.student.student.name
        is QuickAddAction.AddNew -> action.name
    }

    private fun clearQuery() = local.update { state ->
        if (state.quickQuery.isEmpty()) state else state.copy(quickQuery = "", quickQueryClears = state.quickQueryClears + 1)
    }

    /** Only into the blank field of the same visit: newer text and another Load win over a failed add. */
    private fun restoreQuery(submittedQuery: String, visit: Int) = local.update { state ->
        if (state.visit != visit || state.quickQuery.isNotBlank()) state else state.copy(quickQuery = submittedQuery)
    }

    private data class PendingAdd(val classId: String, val nameKey: String)
}
