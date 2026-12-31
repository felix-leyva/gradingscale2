package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft
import de.felixlf.gradingscale2.entities.features.classes.common.NameWriters
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin UIModel of All students and the open student (phone route and desktop pane). The writes live in the
 * scope-free StudentActions; this class only routes. Command handlers read [stored] and [local], never uiState (it
 * lags one combine behind). A name or query equal to the current one is ignored, so a field that reports its text
 * again never starts a write or a new search.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AllStudentsUIModelImpl(
    override val scope: CoroutineScope,
    getStudents: GetStudentsUseCase,
    getClasses: GetClassesUseCase,
    private val getStudentDetails: GetStudentDetailsUseCase,
    private val renameStudent: RenameStudentUseCase,
    private val studentActions: StudentActions,
    getResultRounding: GetResultRoundingUseCase,
) : AllStudentsUIModel {
    private val local = MutableStateFlow(AllStudentsLocalState())
    private val deletion = StudentDeletion(scope, local, studentActions)

    private val nameWriters = NameWriters(scope) { studentId, name -> renameStudent(studentId, name).isSome() }

    private val selectedStored: Flow<SelectedStudentStored> = local
        .map { it.selectedId }
        .distinctUntilChanged()
        .flatMapLatest(::detailsOf)

    private val stored: StateFlow<AllStudentsStored?> = combine(getStudents(), getClasses(), selectedStored, ::AllStudentsStored)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    override val uiState: StateFlow<AllStudentsUIState> =
        combine(stored, local, nameWriters.status, getResultRounding(), AllStudentsUIStateBuilder::of)
            .onEach { settleNameDraft() }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AllStudentsUIState.Loading)

    override fun sendCommand(command: AllStudentsCommand) {
        when (command) {
            is AllStudentsCommand.Search -> if (command.query != local.value.query) local.update { it.copy(query = command.query) }
            is AllStudentsCommand.Select -> select(command.studentId)
            else -> currentStudent()?.let { onStudentCommand(it, command) }
        }
    }

    private fun onStudentCommand(details: StudentDetails, command: AllStudentsCommand) {
        val studentId = details.student.id
        when (command) {
            is AllStudentsCommand.EditName -> editName(details, command.name)
            is AllStudentsCommand.RemoveFromClass -> removeFromClass(details, command.classId)
            is AllStudentsCommand.AddToClass -> addToClass(details, command.classId)
            AllStudentsCommand.Delete -> deletion.delete(studentId, displayedName(details))
            AllStudentsCommand.ConfirmDelete -> deletion.confirm(studentId, displayedName(details))
            AllStudentsCommand.CancelDelete -> deletion.cancel()
            is AllStudentsCommand.Search, is AllStudentsCommand.Select -> Unit
        }
    }

    /**
     * A student who is gone (deleted here or elsewhere) closes their sheet or panel for good: the selection is cleared, so
     * a later restore (an Undo from another screen) does not reopen it by itself. Loading only for a new student: a
     * re-collection of the same one (back from another app after the stop timeout) keeps the last value until the
     * database answers, so the open sheet or panel stays as it is.
     */
    private fun detailsOf(studentId: String?): Flow<SelectedStudentStored> = studentId?.let { id ->
        getStudentDetails(id)
            .map<_, SelectedStudentStored> { SelectedStudentStored.Found(id, it) }
            .onStart { if (storedStudentId() != id) emit(SelectedStudentStored.Loading(id)) }
            .onEach { if (it is SelectedStudentStored.Found && it.details == null && local.value.selectedId == id) select(null) }
    } ?: flowOf(SelectedStudentStored.None)

    private fun storedStudentId(): String? = (stored.value?.selected as? SelectedStudentStored.Found)?.studentId

    /** A new student gets a fresh draft and confirmation; the previous writer still drains its last name. */
    private fun select(studentId: String?) {
        if (studentId == local.value.selectedId) return
        nameWriters.open(studentId)
        local.update { AllStudentsLocalState(query = it.query, selectedId = studentId) }
    }

    private fun currentStudent(): StudentDetails? {
        val selected = stored.value?.selected as? SelectedStudentStored.Found ?: return null
        return selected.details?.takeIf { selected.studentId == local.value.selectedId }
    }

    /** The name as shown (draft included), so a snackbar right after a rename names the student as typed. */
    private fun displayedName(details: StudentDetails): String = local.value.nameDraft?.name ?: details.student.name

    private fun editName(details: StudentDetails, name: String) {
        if (name == displayedName(details)) return
        local.update { it.copy(nameDraft = it.nameDraft?.typed(name) ?: NameDraft(details.student.name, name)) }
        nameWriters.submit(name)
    }

    private fun settleNameDraft() {
        val storedName = currentStudent()?.student?.name ?: return
        local.update { it.copy(nameDraft = nameWriters.settle(it.nameDraft, storedName)) }
    }

    private fun removeFromClass(details: StudentDetails, classId: String) {
        val schoolClass = details.classes.firstOrNull { it.id == classId } ?: return
        val name = displayedName(details)
        scope.launch { studentActions.removeFromClass(details.student.id, name, classId, schoolClass.name) }
    }

    private fun addToClass(details: StudentDetails, classId: String) {
        val schoolClass = stored.value?.classes?.firstOrNull { it.schoolClass.id == classId }?.schoolClass ?: return
        val name = displayedName(details)
        scope.launch { studentActions.addToClass(details.student.id, name, classId, schoolClass.name) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
