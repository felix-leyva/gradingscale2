package de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_error_saving
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIState.State
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.uimodel.MoleculeUIModel
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.uimodel.asState
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.UpdateGradeScaleUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class UpsertGradeScaleUIStateFactory(
    private val getAllGradeScalesUseCase: GetAllGradeScalesUseCase,
    private val insertGradeScaleUseCase: InsertGradeScaleUseCase,
    private val updateGradeScaleUseCase: UpdateGradeScaleUseCase,
    private val showSnackbarUseCase: ShowSnackbarUseCase,
    override val stateProducer: StateProducer,
) : MoleculeUIModel<UpsertGradeScaleUIState, UpserGradeScaleUIEvent> {
    private var newGradeScaleName by mutableStateOf("")
    private var uiSaveState by mutableStateOf<State>(State.Loading)
    private var operation by mutableStateOf<State.Operation?>(null)
    private var initializedOperation by mutableStateOf<State.Operation?>(null)

    override val uiState: StateFlow<UpsertGradeScaleUIState> by stateProducer {
        val allGradeScalesFlow = remember { getAllGradeScalesUseCase() }
        val existingGradeScaleNames = allGradeScalesFlow.asState(persistentListOf()).map { gradeScale ->
            GradeScaleNameAndId(
                name = gradeScale.gradeScaleName,
                id = gradeScale.id,
            )
        }.toImmutableList()

        LaunchedEffect(existingGradeScaleNames, operation) {
            val currentOp = operation ?: return@LaunchedEffect
            if (initializedOperation == currentOp) return@LaunchedEffect
            when (currentOp) {
                is State.Operation.Insert -> {
                    uiSaveState = State.Loaded(currentOp)
                    initializedOperation = currentOp
                }

                is State.Operation.Update -> {
                    val gradeScale = existingGradeScaleNames.find { it.id == currentOp.currentGradeScaleId }
                    if (gradeScale != null || existingGradeScaleNames.isNotEmpty()) {
                        newGradeScaleName = gradeScale?.name ?: ""
                        uiSaveState = State.Loaded(currentOp)
                        initializedOperation = currentOp
                    }
                }
            }
        }

        UpsertGradeScaleUIState(
            existingGradeScaleNames = existingGradeScaleNames,
            newName = newGradeScaleName,
            state = uiSaveState,
        )
    }

    override fun sendCommand(command: UpserGradeScaleUIEvent) {
        when (command) {
            is UpserGradeScaleUIEvent.SetNewName -> newGradeScaleName = command.name
            is UpserGradeScaleUIEvent.Save -> save(command)
            is UpserGradeScaleUIEvent.SetOperation -> operation = command.operation
        }
    }

    private fun save(event: UpserGradeScaleUIEvent.Save) {
        if (uiSaveState == State.Loading || uiSaveState is State.Success) return
        uiSaveState = State.Loading
        scope.launch {
            val id = (operation as? State.Operation.Update)?.currentGradeScaleId
            when {
                id != null -> updateGradeScaleUseCase(
                    gradeScaleId = id,
                    gradeScaleName = newGradeScaleName,
                    defaultGradeName = event.defaultGradeName,
                )

                else -> insertGradeScaleUseCase(
                    gradeScaleName = newGradeScaleName,
                    defaultGradeName = event.defaultGradeName,
                )
            }.onSome { uiSaveState = State.Success(it) }.onNone {
                uiSaveState = State.SaveError
                showSnackbarUseCase(message = Res.string.gradescale_list_dialog_error_saving, actionLabel = null, duration = null)
            }
        }
    }
}

/**
 * UI Event for the UpsertGradeScaleDialog
 */
internal sealed interface UpserGradeScaleUIEvent {

    /**
     * Set the current grade scale id, if the dialog is used to update a grade scale
     */
    data class SetOperation(val operation: State.Operation) : UpserGradeScaleUIEvent

    /**
     * Set the new name for the grade scale
     */
    data class SetNewName(val name: String) : UpserGradeScaleUIEvent

    /**
     * Save the grade scale
     * @param defaultGradeName the default grade name for the grade scale - which is provided by the localisation service
     */
    data class Save(val defaultGradeName: String) : UpserGradeScaleUIEvent
}
