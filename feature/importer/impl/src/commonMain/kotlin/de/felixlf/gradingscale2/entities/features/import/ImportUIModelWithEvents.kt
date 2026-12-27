package de.felixlf.gradingscale2.entities.features.import

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.core.ui.resources.import_grade_open_import_dialog_error
import de.felixlf.gradingscale2.core.ui.resources.import_grade_save_success_message
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.uimodel.MoleculeUIModelWithEvents
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

internal class ImportUIModelWithEvents(
    override val stateProducer: StateProducer,
    private val getRemoteGradeScalesUseCase: GetRemoteGradeScalesUseCase,
    private val getRemoteGradeScaleUseCase: GetRemoteGradeScaleUseCase,
    private val importRemoteGradeScaleIntoDbUseCase: ImportRemoteGradeScaleIntoDbUseCase,
    private val showSnackbarUseCase: ShowSnackbarUseCase,
    private val trackErrorUseCase: TrackErrorUseCase,
) : MoleculeUIModelWithEvents<ImportUIState, ImportCommand, ImportUIEvent> {

    override val events: Channel<ImportUIEvent> = Channel()
    internal var countriesAndGrades: ImmutableList<CountryGradingScales> by mutableStateOf(persistentListOf())
    internal var displayedGradeScaleDTO: GradeScaleDTO? by mutableStateOf(null)
    private var selectedCountry: Country? by mutableStateOf(null)
    private var error: StringResource? by mutableStateOf(null)
    private var isLoading by mutableStateOf(true)
    private var isImporting = false
    private var isOpening = false
    private var saveFailed by mutableStateOf(false)

    override val uiState: StateFlow<ImportUIState> by stateProducer {
        LaunchedEffect(Unit) { loadGrades() }
        ImportUIState(
            countryGradingScales = countriesAndGrades,
            displayedGradeScaleDTO = displayedGradeScaleDTO,
            selectedCountry = selectedCountry,
            isLoading = isLoading,
            error = error,
            saveFailed = saveFailed,
        )
    }

    private suspend fun loadGrades() {
        error = null
        isLoading = true
        try {
            getRemoteGradeScalesUseCase()
                .onRight { countriesAndGrades = it }
                .onLeft {
                    trackErrorUseCase("$TAG#loadGrades", it.message, it.code)
                    error = Res.string.import_grade_get_remote_grades_error
                }
        } finally {
            isLoading = false
        }
    }

    override fun sendCommand(command: ImportCommand) {
        when (command) {
            is ImportCommand.ImportGradeScale -> {
                if (isImporting) return
                val dto = displayedGradeScaleDTO ?: return
                isImporting = true
                saveFailed = false
                doLoadingOperation {
                    try {
                        importRemoteGradeScaleIntoDbUseCase(dto)
                            .onSome {
                                displayedGradeScaleDTO = null
                                scope.launch {
                                    showSnackbarUseCase(
                                        message = Res.string.import_grade_save_success_message,
                                        actionLabel = null,
                                        duration = ShowSnackbarUseCase.SnackbarDuration.Short,
                                    )
                                }
                            }
                            // The teacher may have moved on to another scale while this one was saving.
                            .onNone { if (displayedGradeScaleDTO == dto) saveFailed = true }
                    } finally {
                        isImporting = false
                    }
                }
            }

            is ImportCommand.OpenImportDialog -> {
                // The slower answer of two taps would replace the scale which the teacher reads by then.
                if (isOpening) return
                isOpening = true
                saveFailed = false
                error = null
                doLoadingOperation {
                    try {
                        getRemoteGradeScaleUseCase(command.countryAndName)
                            .onRight { displayedGradeScaleDTO = it }
                            .onLeft {
                                trackErrorUseCase("$TAG#loadGrades", it.message, it.code)
                                error = Res.string.import_grade_open_import_dialog_error
                            }
                    } finally {
                        isOpening = false
                    }
                }
            }

            is ImportCommand.SelectCountry -> selectedCountry = command.country
            ImportCommand.DismissImportDialog -> {
                displayedGradeScaleDTO = null
                error = null
                saveFailed = false
            }

            ImportCommand.Refresh -> scope.launch { loadGrades() }
        }
    }

    private fun doLoadingOperation(operation: suspend () -> Unit) {
        scope.launch {
            isLoading = true
            try {
                operation()
            } finally {
                isLoading = false
            }
        }
    }

    private companion object {
        const val TAG = "ImportUIModel"
    }
}
