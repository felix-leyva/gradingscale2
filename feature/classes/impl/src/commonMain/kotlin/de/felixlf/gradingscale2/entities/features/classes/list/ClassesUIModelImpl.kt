package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOptions
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin UIModel of the list of classes. Command handlers read [stored] and [local], never uiState, which lags one
 * combine behind (and stays at its initial value without a subscriber).
 */
internal class ClassesUIModelImpl(
    override val scope: CoroutineScope,
    getClasses: GetClassesUseCase,
    getStudents: GetStudentsUseCase,
    private val classCreator: ClassCreator,
) : ClassesUIModel {
    override val events: Channel<ClassesUIEvent> = Channel(Channel.BUFFERED)

    private val local = MutableStateFlow(ClassesLocalState())

    private val stored: StateFlow<ClassesStored?> = combine(getClasses(), getStudents(), ::ClassesStored)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    override val uiState: StateFlow<ClassesUIState> = combine(stored, local) { stored, local ->
        stored?.let { ClassesUIStateBuilder.of(it.classes, it.students, local) } ?: ClassesUIState.Loading
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ClassesUIState.Loading)

    override fun sendCommand(command: ClassesCommand) {
        when (command) {
            is ClassesCommand.Select -> local.update { it.copy(requestedSelection = command.selection) }
            is ClassesCommand.SelectNextActive -> selectNextActive(command.excludingClassId)
            is ClassesCommand.CreateClass -> create(command)
        }
    }

    /** The answer to an archive or delete can arrive late: a selection the user made since then stays. */
    private fun selectNextActive(excludingClassId: String) {
        val requested = local.value.requestedSelection
        if (requested != null && requested != ClassesSelection.Class(excludingClassId)) return
        val classes = stored.value?.classes ?: return
        local.update { it.copy(requestedSelection = ClassesUIStateBuilder.nextActive(excludingClassId, classes)) }
    }

    private fun create(command: ClassesCommand.CreateClass) {
        if (local.value.isCreating) return
        local.update { it.copy(isCreating = true) }
        val copySources = CopySourceOptions.of(stored.value?.classes.orEmpty())
        scope.launch {
            classCreator.create(command.name, command.copyFromClassId, copySources, command.announce).onSome { newId ->
                local.update { it.copy(requestedSelection = ClassesSelection.Class(newId)) }
                events.send(ClassesUIEvent.ClassCreated(newId))
            }
            local.update { it.copy(isCreating = false) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
