package de.felixlf.gradingscale2.features.import

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_country_and_scale_name
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.entities.models.remote.CountryAndName
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.features.import.components.CountryFilter
import de.felixlf.gradingscale2.features.import.components.ImportErrorContent
import de.felixlf.gradingscale2.features.import.components.ImportGradeScalesList
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.LoadingContent
import de.felixlf.gradingscale2.uicomponents.PrivacyPolicyLink
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import dev.chrisbanes.haze.hazeSource
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ImportScreen(
    modifier: Modifier = Modifier,
    viewModel: ImportViewModelWithEvents = koinViewModel<ImportViewModelWithEvents>(),
) {
    val uiState by viewModel.uiState.collectAsState()

    ImportScreen(
        modifier = modifier,
        uiState = uiState,
        onSendCommand = viewModel::sendCommand,
    )
}

@Composable
internal fun ImportScreen(
    modifier: Modifier = Modifier,
    uiState: ImportUIState,
    onSendCommand: (ImportCommand) -> Unit,
) {
    Column(
        modifier = modifier.hazeSource(LocalHazeState.current).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                uiState.isLoading && uiState.countryGradingScales.isEmpty() -> LoadingContent()

                uiState.error != null -> ImportErrorContent(error = stringResource(uiState.error!!)) {
                    onSendCommand(ImportCommand.Refresh)
                }

                else -> MainContent(
                    uiState = uiState,
                    onSendCommand = onSendCommand,
                )
            }
        }
        // Outside the states above: the policy must be readable while the catalogue loads or fails too.
        PrivacyPolicyLink()
    }

    uiState.displayedGradeScaleDTO?.let { loadedGradeScaleDTO ->
        ImportDialog(
            gradeScale = loadedGradeScaleDTO,
            saveFailed = uiState.saveFailed,
            onConfirm = { onSendCommand(ImportCommand.ImportGradeScale) },
            onDismiss = { onSendCommand(ImportCommand.DismissImportDialog) },
        )
    }
}

@Composable
private fun MainContent(
    uiState: ImportUIState,
    onSendCommand: (ImportCommand) -> Unit,
) {
    val hasScales = uiState.shownCountryGradingScales.isNotEmpty()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CountryFilter(
                    countries = uiState.uniqueCountryNames,
                    selectedCountry = uiState.selectedCountry,
                    onSelectCountry = { onSendCommand(ImportCommand.SelectCountry(it)) },
                    modifier = Modifier.weight(1f).coachMarkAnchor(CoachMarkTarget.ImportCountry),
                )
                if (hasScales) {
                    Spacer(modifier = Modifier.width(4.dp))
                    CoachMarkHelpButton(CoachMarkScreen.Import)
                }
            }

            Text(
                text = stringResource(Res.string.import_country_and_scale_name),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                style = MaterialTheme.typography.titleMedium,
            )

            HorizontalDivider(Modifier)

            ImportGradeScalesList(
                countryGradingScales = uiState.shownCountryGradingScales,
                onGradeScaleClick = { country, name ->
                    onSendCommand(ImportCommand.OpenImportDialog(CountryAndName(country, name)))
                },
                modifier = Modifier.coachMarkAnchor(CoachMarkTarget.ImportList, isReady = hasScales),
            )
        }
        if (uiState.isLoading && uiState.countryGradingScales.isNotEmpty()) {
            LoadingContent()
        }
    }
}

@Preview
@Composable
internal fun ImportScreenPreviewLoadingInitial() {
    MaterialTheme {
        Surface {
            ImportScreen(
                uiState = ImportUIState(
                    error = null,
                    isLoading = true,
                    countryGradingScales = persistentListOf(),
                    displayedGradeScaleDTO = null,
                    selectedCountry = null,
                ),
                onSendCommand = {},
            )
        }
    }
}

@OptIn(InternalResourceApi::class)
@Preview
@Composable
internal fun ImportScreenPreviewError() {
    MaterialTheme {
        Surface {
            ImportScreen(
                uiState = ImportUIState(
                    error = Res.string.import_grade_get_remote_grades_error,
                    isLoading = false,
                    countryGradingScales = persistentListOf(),
                    displayedGradeScaleDTO = null,
                    selectedCountry = null,
                ),
                onSendCommand = {},
            )
        }
    }
}

@FormFactorPreviews
@Preview
@Composable
internal fun ImportScreenPreviewMainContent() {
    MaterialTheme {
        Surface {
            ImportScreen(
                uiState = ImportUIState(
                    selectedCountry = null,
                    error = null,
                    isLoading = false,
                    countryGradingScales = persistentListOf(
                        CountryGradingScales("Germany", listOf("German Scale 1", "German Scale 2")),
                        CountryGradingScales("Spain", listOf("Spanish Scale A", "Spanish Scale B")),
                    ),
                    displayedGradeScaleDTO = null,
                ),
                onSendCommand = {},
            )
        }
    }
}

@Preview
@Composable
internal fun ImportScreenPreviewMainContentLoading() {
    MaterialTheme {
        Surface {
            ImportScreen(
                uiState = ImportUIState(
                    isLoading = true,
                    selectedCountry = "Germany",
                    countryGradingScales = persistentListOf(),
                    error = null,
                    displayedGradeScaleDTO = null,
                ),
                onSendCommand = {},
            )
        }
    }
}

@Preview
@Composable
internal fun ImportScreenPreviewImportDialog() {
    MaterialTheme {
        Surface {
            ImportScreen(
                uiState = ImportUIState(
                    selectedCountry = "Germany",
                    countryGradingScales = persistentListOf(
                        CountryGradingScales("Germany", listOf("German Scale 1", "German Scale 2")),
                        CountryGradingScales("Spain", listOf("Spanish Scale A", "Spanish Scale B")),
                    ),
                    error = null,
                    isLoading = false,
                    displayedGradeScaleDTO = GradeScaleDTO(
                        country = "Germany",
                        gradeScaleName = "German Scale 1",
                        grades = listOf(
                            GradeDTO("1", 1.0),
                            GradeDTO("2", 0.8),
                            GradeDTO("3", 0.6),
                            GradeDTO("4", 0.4),
                            GradeDTO("5", 0.2),
                            GradeDTO("6", 0.0),
                        ),
                    ),
                ),
                onSendCommand = {},
            )
        }
    }
}
