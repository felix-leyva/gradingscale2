package de.felixlf.gradingscale2.entities.features.list.upsertgradedialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.uimodel.MoleculeUIModel
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.usecases.GetGradeByUUIDUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertGradeUseCase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * This class is responsible for managing the UI state of the edit grade dialog.
 */
internal class UpsertGradeUIFactory(
    private val getGradeByUUIDUseCase: GetGradeByUUIDUseCase,
    private val insertGradeUseCase: InsertGradeUseCase,
    private val upsertGradeUseCase: UpsertGradeUseCase,
    private val getGradeScaleByIdUseCase: GetGradeScaleByIdUseCase,
    override val stateProducer: StateProducer,
) : MoleculeUIModel<UpsertGradeUIState, UpsertGradeUIEvent> {

    private var gradeScaleId by mutableStateOf<String?>(null)
    private var currentGradeScale by mutableStateOf<GradeScale?>(null)

    private var gradeUUID by mutableStateOf<String?>(null)
    private var selectedGrade by mutableStateOf<Grade?>(null)

    private var gradeName by mutableStateOf<String?>(null)
    private var percentage by mutableStateOf<String?>(null)
    private var isSaving = false
    private var isSaved by mutableStateOf(false)
    private var saveFailed by mutableStateOf(false)

    override val uiState: StateFlow<UpsertGradeUIState> by stateProducer {
        initUi()
        UpsertGradeUIState(
            grade = selectedGrade,
            percentage = percentage,
            name = gradeName,
            gradeScale = currentGradeScale,
            selectedGrade = selectedGrade,
            isSaved = isSaved,
            saveFailed = saveFailed,
        )
    }

    @Composable
    private fun initUi() {
        LaunchedEffect(gradeScaleId) {
            gradeScaleId?.let { getGradeScaleByIdUseCase(it) }?.filterNotNull()?.collect {
                currentGradeScale = it
            }
        }

        LaunchedEffect(gradeUUID) {
            val loaded = gradeUUID?.let { getGradeByUUIDUseCase(it) }?.filterNotNull()?.firstOrNull() ?: return@LaunchedEffect
            selectedGrade = loaded
            gradeName = loaded.namedGrade
            percentage = loaded.percentageInputText()
            gradeScaleId = loaded.idOfGradeScale
        }
    }

    override fun sendCommand(command: UpsertGradeUIEvent) {
        when (command) {
            is UpsertGradeUIEvent.SetGradeScaleId -> gradeScaleId = command.id
            is UpsertGradeUIEvent.SetGradeUUID -> gradeUUID = command.uuid
            is UpsertGradeUIEvent.SetGradeName -> updateGradeName(command)
            is UpsertGradeUIEvent.SetPercentage -> upgradePercentage(command)
            is UpsertGradeUIEvent.Save, is UpsertGradeUIEvent.SaveAsNew -> save(command)
            is UpsertGradeUIEvent.Delete -> TODO()
        }
    }

    private fun save(event: UpsertGradeUIEvent) {
        if (isSaving || isSaved) return
        val name = gradeName?.takeIf { it.isNotBlank() } ?: return
        val parsedPercentage = percentage?.toFraction(selectedGrade)
            ?.takeIf { it in 0.0..1.0 }
            ?: return
        val scaleId = gradeScaleId ?: return
        val currentSelectedGrade = selectedGrade
        val validationState = UpsertGradeUIState(
            name = gradeName,
            percentage = percentage,
            grade = currentSelectedGrade,
            gradeScale = currentGradeScale,
            selectedGrade = currentSelectedGrade,
            isSaved = isSaved,
        )
        val shouldUpdate = event is UpsertGradeUIEvent.Save && currentSelectedGrade != null && validationState.isSaveButtonEnabled
        val shouldInsert = event is UpsertGradeUIEvent.SaveAsNew && validationState.isSaveNewButtonEnabled
        if (!shouldUpdate && !shouldInsert) return

        isSaving = true
        saveFailed = false
        scope.launch {
            try {
                val succeeded = if (shouldUpdate) {
                    val updatedGrade = currentSelectedGrade.copy(namedGrade = name, percentage = parsedPercentage)
                    upsertGradeUseCase(updatedGrade).isSome()
                } else {
                    insertGradeUseCase(gradeScaleId = scaleId, percentage = parsedPercentage, namedGrade = name).isRight()
                }
                isSaved = succeeded
                saveFailed = !succeeded
            } finally {
                isSaving = false
            }
        }
    }

    // Only a real change hides a failed save: a field also sends its unchanged text when it loses focus.
    private fun upgradePercentage(event: UpsertGradeUIEvent.SetPercentage) {
        if (event.percentage != percentage) saveFailed = false
        percentage = event.percentage
    }

    private fun updateGradeName(event: UpsertGradeUIEvent.SetGradeName) {
        if (event.name != gradeName) saveFailed = false
        gradeName = event.name
    }
}

internal sealed interface UpsertGradeUIEvent {
    data class SetGradeScaleId(val id: String) : UpsertGradeUIEvent
    data class SetGradeUUID(val uuid: String) : UpsertGradeUIEvent
    data class SetGradeName(val name: String) : UpsertGradeUIEvent
    data class SetPercentage(val percentage: String) : UpsertGradeUIEvent
    data object Save : UpsertGradeUIEvent
    data object SaveAsNew : UpsertGradeUIEvent
    data object Delete : UpsertGradeUIEvent
}
