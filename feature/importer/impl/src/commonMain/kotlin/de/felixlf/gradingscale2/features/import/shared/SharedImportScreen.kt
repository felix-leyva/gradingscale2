package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.features.shared.officialScales
import de.felixlf.gradingscale2.entities.models.remote.CountryAndName
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.features.import.ImportViewModelWithEvents
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.country.deviceCountryCode
import org.koin.compose.viewmodel.koinViewModel

/** Import where sharing is available: the public grade scales as "Official" beside what teachers shared. */
@Composable
internal fun SharedImportScreen(
    place: ImportPlace,
    onPlaceChange: (ImportPlace) -> Unit,
    modifier: Modifier = Modifier,
    importViewModel: ImportViewModelWithEvents = koinViewModel(),
    sharedViewModel: SharedImportViewModel = koinViewModel(),
) {
    val imported by importViewModel.uiState.collectAsStateWithLifecycle()
    val shared by sharedViewModel.uiState.collectAsStateWithLifecycle()
    val country = place.country ?: deviceCountryCode()
    LaunchedEffect(place.part, country) {
        sharedViewModel.sendCommand(SharedImportCommand.Show(place.part.type, country))
    }
    if (shared.preview != SharedPreviewState.None) {
        PreviewBackHandler { sharedViewModel.sendCommand(SharedImportCommand.Close) }
    }
    val official = remember(imported.countryGradingScales, country, shared.query) {
        officialScales(imported.countryGradingScales, country, shared.query)
    }
    SharedImportContent(
        state = SharedScreenState(
            part = place.part,
            country = country,
            shared = shared,
            official = OfficialListState(scales = official, isLoading = imported.isLoading, error = imported.error),
        ),
        layout = currentAdaptiveLayout(),
        callbacks = SharedScreenCallbacks(
            onCommand = sharedViewModel::sendCommand,
            onSelectPart = { onPlaceChange(place.copy(part = it)) },
            onSelectCountry = { onPlaceChange(place.copy(country = it)) },
            onOpenOfficial = {
                importViewModel.sendCommand(ImportCommand.OpenImportDialog(CountryAndName(it.country, it.name)))
            },
            onRetryOfficial = { importViewModel.sendCommand(ImportCommand.Refresh) },
        ),
        modifier = modifier,
    )
    imported.displayedGradeScaleDTO?.let { scale ->
        ImportDialog(
            gradeScale = scale,
            saveFailed = imported.saveFailed,
            onConfirm = { importViewModel.sendCommand(ImportCommand.ImportGradeScale) },
            onDismiss = { importViewModel.sendCommand(ImportCommand.DismissImportDialog) },
        )
    }
}

private val ImportPart.type: SharedType
    get() = when (this) {
        ImportPart.GradeScales -> SharedType.GradeScales
        ImportPart.Rubrics -> SharedType.Rubrics
    }

/** Composed only while something is open, so that otherwise Back leaves the tab. */
@Composable
private fun PreviewBackHandler(onBack: () -> Unit) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCancelled = {},
        onBackCompleted = onBack,
    )
}
