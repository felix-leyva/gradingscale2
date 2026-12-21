package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOptions
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.common.SerializedLatestWriter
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

    /** One writer per loaded id; it needs this UIModel's scope, so it cannot live in a scope-free collaborator. */
    private var nameWriter: SerializedLatestWriter<String>? = null
    private val nameStatus = MutableStateFlow<StateFlow<NameSaveStatus>>(MutableStateFlow(NameSaveStatus.Saved))

    private val stored: StateFlow<ClassStored> = local
        .map { it.classId }
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest(::storedOf)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ClassStored.Loading)

    override val uiState: StateFlow<ClassUIState> = combine(stored, local, nameStatus.flatMapLatest { it }, ClassUIStateBuilder::of)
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
        val writer = SerializedLatestWriter(scope) { name: String -> renameClass(classId, name).isSome() }
        nameWriter = writer
        nameStatus.value = writer.status
        local.value = ClassLocalState(classId = classId)
    }

    private fun currentClass(): ClassStored.Found? =
        (stored.value as? ClassStored.Found)?.takeIf { it.classId == local.value.classId }

    /** The name as shown (draft included), so a snackbar right after a rename names the class as typed. */
    private fun className(found: ClassStored.Found): String = local.value.nameDraft ?: found.details.schoolClass.name

    private fun editName(found: ClassStored.Found, name: String) {
        if (name == className(found)) return
        local.update { it.copy(nameDraft = name) }
        nameWriter?.submit(name)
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
        busy(found) { isCurrent ->
            if (action() && closeReason != null && isCurrent()) events.send(ClassUIEvent.Closed(closeReason))
        }

    private fun createClass(found: ClassStored.Found, name: String, copyFromClassId: String?) = busy(found) { isCurrent ->
        classCreator.create(name, copyFromClassId, CopySourceOptions.of(found.classes))
            .onSome { if (isCurrent()) events.send(ClassUIEvent.ClassCreated(it)) }
    }

    /**
     * Runs [block] with isBusy set. Load(otherId) meanwhile (a desktop class switch) reset the state: the result then
     * belongs to the previous class, so [block] checks isCurrent before sending an event, and the new class's isBusy
     * is left alone.
     */
    private fun busy(found: ClassStored.Found, block: suspend (isCurrent: () -> Boolean) -> Unit) {
        if (local.value.isBusy) return
        local.update { it.copy(isBusy = true) }
        val isCurrent = { local.value.classId == found.classId }
        scope.launch {
            block(isCurrent)
            local.update { state -> if (state.classId == found.classId) state.copy(isBusy = false) else state }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
