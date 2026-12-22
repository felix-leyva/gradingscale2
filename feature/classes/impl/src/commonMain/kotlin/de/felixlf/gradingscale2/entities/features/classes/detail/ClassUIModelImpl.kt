package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOptions
import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft
import de.felixlf.gradingscale2.entities.features.classes.common.NameWriters
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin UIModel of one class (phone route and desktop pane). The writes live in the scope-free collaborators;
 * this class only routes. Command handlers read [stored] and [local], never uiState (it lags one combine behind).
 * Mirrored fields echo every value pushed into them, so a command equal to the current value is ignored.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ClassUIModelImpl(
    override val scope: CoroutineScope,
    private val getClass: GetClassUseCase,
    private val getStudents: GetStudentsUseCase,
    private val getClasses: GetClassesUseCase,
    private val renameClass: RenameClassUseCase,
    private val memberActions: ClassMemberActions,
    private val lifecycleActions: ClassLifecycleActions,
    private val classCreator: ClassCreator,
) : ClassUIModel {
    override val events: Channel<ClassUIEvent> = Channel(Channel.BUFFERED)

    private val local = MutableStateFlow(ClassLocalState())
    private val quickAdd = ClassQuickAdd(scope, local, memberActions)
    private val addStudents = ClassAddStudents(scope, local, memberActions)

    private val nameWriters = NameWriters(scope) { classId, name -> renameClass(classId, name).isSome() }

    private val stored: StateFlow<ClassStored> = local
        .map { it.classId }
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest(::storedOf)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ClassStored.Loading)

    override val uiState: StateFlow<ClassUIState> = combine(stored, local, nameWriters.status, ClassUIStateBuilder::of)
        .onEach { settleNameDraft() }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ClassUIState.Loading)

    override fun sendCommand(command: ClassCommand) {
        if (command is ClassCommand.Load) return load(command.classId)
        val found = currentClass() ?: return
        when (command) {
            is ClassCommand.EditName -> editName(found, command.name)
            is ClassCommand.QuickAddQueryChanged -> local.update { it.copy(quickQuery = command.query) }
            ClassCommand.QuickAddSubmit -> quickAdd.submit(found, className(found))
            ClassCommand.QuickAddNew -> quickAdd.addNew(found, className(found))
            is ClassCommand.AddSuggestion -> quickAdd.addSuggestion(found, className(found), command.studentId)
            is ClassCommand.RemoveMember -> remove(found, command.studentId)
            is ClassCommand.SetArchived -> runBusy(found, closeReason = ClassUIEvent.CloseReason.Archived.takeIf { command.archived }) {
                lifecycleActions.setArchived(found.classId, className(found), command.archived)
            }
            ClassCommand.Delete -> if (!found.details.isUsed) {
                runBusy(found, closeReason = ClassUIEvent.CloseReason.Deleted) { lifecycleActions.delete(found.classId, className(found)) }
            }
            is ClassCommand.CreateClass -> createClass(found, command.name, command.copyFromClassId)
            is ClassCommand.AddStudents -> addStudents.handle(found, className(found), command.command)
            is ClassCommand.Load -> Unit
        }
    }

    /**
     * Loading only for a new id. A re-collection of the same id (resubscribe after the stop timeout, e.g. back from
     * another app) keeps the last value until the database answers, so open windows (Add students) stay as they are.
     */
    private fun storedOf(classId: String): Flow<ClassStored> =
        combine(getClass(classId), getStudents(), getClasses()) { details, students, classes ->
            details?.let { ClassStored.Found(classId, it, students, classes) } ?: ClassStored.Missing(classId)
        }.onStart { if (stored.value.classIdOrNull() != classId) emit(ClassStored.Loading) }

    private fun load(classId: String) {
        if (local.value.classId == classId) return
        nameWriters.open(classId)
        local.update { ClassLocalState(classId = classId, visit = it.visit + 1) }
    }

    private fun currentClass(): ClassStored.Found? =
        (stored.value as? ClassStored.Found)?.takeIf { it.classId == local.value.classId }

    /** The name as shown (draft included), so a snackbar right after a rename names the class as typed. */
    private fun className(found: ClassStored.Found): String = local.value.nameDraft?.name ?: found.details.schoolClass.name

    private fun editName(found: ClassStored.Found, name: String) {
        if (name == className(found)) return
        val storedName = found.details.schoolClass.name
        local.update { it.copy(nameDraft = it.nameDraft?.typed(name) ?: NameDraft(storedName, name)) }
        nameWriters.submit(name)
    }

    private fun settleNameDraft() {
        val storedName = currentClass()?.details?.schoolClass?.name ?: return
        local.update { it.copy(nameDraft = nameWriters.settle(it.nameDraft, storedName)) }
    }

    private fun remove(found: ClassStored.Found, studentId: String) {
        val member = found.details.members.firstOrNull { it.student.id == studentId } ?: return
        val name = className(found)
        scope.launch {
            memberActions.remove(found.classId, name, studentId, member.student.name, keepsGrades = found.details.isUsed)
        }
    }

    /** Archive / Delete: one at a time; [closeReason] is sent only after a successful write. */
    private fun runBusy(found: ClassStored.Found, closeReason: ClassUIEvent.CloseReason?, action: suspend () -> Boolean) =
        busy { isCurrent ->
            if (action() && closeReason != null && isCurrent()) events.send(ClassUIEvent.Closed(found.classId, closeReason))
        }

    private fun createClass(found: ClassStored.Found, name: String, copyFromClassId: String?) = busy { isCurrent ->
        classCreator.create(name, copyFromClassId, CopySourceOptions.of(found.classes))
            .onSome { if (isCurrent()) events.send(ClassUIEvent.ClassCreated(it)) }
    }

    /**
     * Runs [block] with isBusy set. A Load meanwhile (a desktop class switch, also away and back) reset the state: the
     * result then belongs to the previous visit, so [block] checks isCurrent before sending an event, and the isBusy of
     * the new visit is left alone.
     */
    private fun busy(block: suspend (isCurrent: () -> Boolean) -> Unit) {
        if (local.value.isBusy) return
        local.update { it.copy(isBusy = true) }
        val visit = local.value.visit
        val isCurrent = { local.value.visit == visit }
        scope.launch {
            block(isCurrent)
            local.update { state -> if (state.visit == visit) state.copy(isBusy = false) else state }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
