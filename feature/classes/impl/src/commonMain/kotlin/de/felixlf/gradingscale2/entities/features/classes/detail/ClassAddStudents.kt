package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.entities.features.classes.addstudents.OtherClassesPickerBuilder
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PastePreviewBuilder
import de.felixlf.gradingscale2.entities.rubric.PastedName
import de.felixlf.gradingscale2.entities.rubric.StudentNameParser
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Add students commands of one class, split out of ClassUIModelImpl (ClassQuickAdd precedent). Owns no state: it
 * reads and updates the UIModel's [local] state, decides from the stored data it is handed (never from uiState) and
 * runs on the UIModel's [scope]. While an add runs, the input is frozen (only Open / Close work), because the success
 * reset would wipe anything typed meanwhile.
 */
internal class ClassAddStudents(
    private val scope: CoroutineScope,
    private val local: MutableStateFlow<ClassLocalState>,
    private val memberActions: ClassMemberActions,
) {
    fun handle(found: ClassStored.Found, className: String, command: AddStudentsCommand) {
        val draft = local.value.addStudents
        when (command) {
            AddStudentsCommand.Open -> updateDraft { it.copy(isOpen = true, hasFailed = false) }
            AddStudentsCommand.Close -> if (draft.isOpen) updateDraft { it.copy(isOpen = false) }
            else -> if (draft.isOpen && !draft.isAdding) edit(found, className, draft, command)
        }
    }

    private fun edit(found: ClassStored.Found, className: String, draft: AddStudentsDraft, command: AddStudentsCommand) {
        when (command) {
            is AddStudentsCommand.SelectTab -> updateDraft { it.copy(tab = command.tab) }
            is AddStudentsCommand.EditPaste -> updateDraft {
                it.copy(
                    pasteText = command.text,
                    differentPersonRows = keptOverrides(it, command.text),
                )
            }
            is AddStudentsCommand.ToggleDifferentPerson -> toggleDifferentPerson(found, draft, command)
            is AddStudentsCommand.Search -> updateDraft { it.copy(query = command.query) }
            is AddStudentsCommand.Filter -> updateDraft { it.copy(filterClassId = command.classId) }
            is AddStudentsCommand.TogglePick -> togglePick(found, command.studentId)
            AddStudentsCommand.ToggleSelectAll -> toggleSelectAll(found, draft)
            AddStudentsCommand.Confirm -> confirm(found, className, draft)
            AddStudentsCommand.Open, AddStudentsCommand.Close -> Unit
        }
    }

    /** OQ-4 B: an override survives an edit only while its line still holds exactly the name it was made on. */
    private fun keptOverrides(draft: AddStudentsDraft, text: String) = if (text == draft.pasteText) {
        draft.differentPersonRows
    } else {
        val lines = StudentNameParser.parse(text)
        draft.differentPersonRows.filter { (index, name) -> lines.getOrNull(index) == name }.toPersistentMap()
    }

    private fun toggleDifferentPerson(
        found: ClassStored.Found,
        draft: AddStudentsDraft,
        command: AddStudentsCommand.ToggleDifferentPerson,
    ) {
        if (StudentNameParser.parse(draft.pasteText).getOrNull(command.rowIndex) != command.name) return
        val row = PastePreviewBuilder.match(found.details.schoolClass, found.students, draft).rows.getOrNull(command.rowIndex)
        val overrides = when {
            row is PastedName.Existing -> draft.differentPersonRows.putting(command.rowIndex, command.name)
            row is PastedName.New && row.hasSameNameStudent -> draft.differentPersonRows.removing(command.rowIndex)
            else -> return
        }
        updateDraft { it.copy(differentPersonRows = overrides) }
    }

    private fun togglePick(found: ClassStored.Found, studentId: String) {
        if (!OtherClassesPickerBuilder.isInPool(found.details.schoolClass, found.students, studentId)) return
        updateDraft { draft ->
            val picks = if (studentId in draft.pickedIds) draft.pickedIds.removing(studentId) else draft.pickedIds.adding(studentId)
            draft.copy(pickedIds = picks)
        }
    }

    /** Only while "Select all" is offered; the candidates come from the same builder as the screen. */
    private fun toggleSelectAll(found: ClassStored.Found, draft: AddStudentsDraft) {
        val picker = OtherClassesPickerBuilder.of(found.details.schoolClass, found.students, found.classes, draft)
        val selectAll = picker.selectAll ?: return
        val ids = picker.candidates.map { it.studentId }
        val picks = if (selectAll.isChecked) draft.pickedIds.removingAll(ids) else draft.pickedIds.addingAll(ids)
        updateDraft { it.copy(pickedIds = picks) }
    }

    private fun confirm(found: ClassStored.Found, className: String, draft: AddStudentsDraft) {
        val schoolClass = found.details.schoolClass
        when (draft.tab) {
            AddStudentsTab.TypeOrPaste -> PastePreviewBuilder.match(schoolClass, found.students, draft).let { match ->
                write(found, className, match.existingStudentIds, match.newNames)
            }
            AddStudentsTab.OtherClasses ->
                write(found, className, OtherClassesPickerBuilder.addableIds(schoolClass, found.students, draft), persistentListOf())
        }
    }

    /**
     * The result is applied only while this visit of the class lasts (a Load replaced the draft otherwise, also when the
     * same class is open again). A closed window or a later visit cannot show the inline error, so addMany shows the
     * failure snackbar then.
     */
    private fun write(found: ClassStored.Found, className: String, studentIds: List<String>, newNames: List<String>) {
        if (studentIds.isEmpty() && newNames.isEmpty()) return
        updateDraft { it.copy(isAdding = true, hasFailed = false) }
        val visit = local.value.visit
        val isWindowClosed = { local.value.visit != visit || !local.value.addStudents.isOpen }
        scope.launch {
            val isAdded = memberActions.addMany(found.classId, className, studentIds, newNames, isWindowClosed)
            local.update { state ->
                if (state.visit != visit) return@update state
                val draft = state.addStudents
                state.copy(addStudents = if (isAdded) resetAfterAdd(draft) else draft.copy(isAdding = false, hasFailed = true))
            }
        }
    }

    /** Success closes the window and clears both tabs' input; the tab and the class filter stay (canvas addIds). */
    private fun resetAfterAdd(draft: AddStudentsDraft) = AddStudentsDraft(tab = draft.tab, filterClassId = draft.filterClassId)

    private fun updateDraft(transform: (AddStudentsDraft) -> AddStudentsDraft) =
        local.update { it.copy(addStudents = transform(it.addStudents)) }
}
