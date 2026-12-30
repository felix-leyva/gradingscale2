package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportEvent
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.features.shared.officialScales
import de.felixlf.gradingscale2.entities.models.remote.CountryAndName
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.features.import.ImportViewModelWithEvents
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.LoadingContent
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.country.deviceCountryCode
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import dev.chrisbanes.haze.hazeSource
import org.koin.compose.viewmodel.koinViewModel

/** Import where sharing is available: the public grade scales as "Official" beside what teachers shared. */
@Composable
internal fun SharedImportScreen(
    place: ImportPlace,
    onPlaceChange: (ImportPlace) -> Unit,
    onImported: (part: ImportPart, itemId: String) -> Unit,
    onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    reportWindow: (@Composable (part: ImportPart, shareId: String, onDismiss: () -> Unit) -> Unit)? = null,
    rulesWindow: (@Composable (isReading: Boolean, onAccepted: () -> Unit, onDismiss: () -> Unit) -> Unit)? = null,
    importViewModel: ImportViewModelWithEvents = koinViewModel(),
    sharedViewModel: SharedImportViewModel = koinViewModel(),
) {
    val imported by importViewModel.uiState.collectAsStateWithLifecycle()
    val latest by sharedViewModel.uiState.collectAsStateWithLifecycle()
    val country = place.country ?: deviceCountryCode()
    val shared = latest.shownFor(place.part.type, country)
    val previewed = (shared.preview as? SharedPreviewState.Open)?.id?.value
    // Saved, so that the window outlives a recreated screen. The preview does not outlive the process: without the one
    // it belongs to, the window is dropped, as nothing would show what is being reported.
    var reportedShare by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(previewed) { if (reportedShare != previewed) reportedShare = null }
    var isReadingRules by rememberSaveable { mutableStateOf(false) }
    ObserveAsEvents(sharedViewModel.eventFlow()) { event ->
        when (event) {
            is SharedImportEvent.Imported -> onImported(event.item.type.part, event.item.itemId)
        }
    }
    LaunchedEffect(place.part, country) {
        sharedViewModel.sendCommand(SharedImportCommand.Show(place.part.type, country))
    }
    if (shared.preview != SharedPreviewState.None) {
        PreviewBackHandler { sharedViewModel.sendCommand(SharedImportCommand.Close) }
    }
    val official = remember(imported.countryGradingScales, country, shared.query) {
        officialScales(imported.countryGradingScales, country, shared.query)
    }
    Box(modifier = modifier.hazeSource(LocalHazeState.current).fillMaxSize()) {
        SharedImportContent(
            state = SharedScreenState(
                part = place.part,
                country = country,
                shared = shared,
                official = OfficialListState(
                    scales = official,
                    isLoading = imported.isLoading && imported.countryGradingScales.isEmpty(),
                    error = imported.error.takeUnless { imported.openFailed },
                ),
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
                onOpenMine = { onOpenCopy(place.part, it) },
                onReport = reportWindow?.let { { id: ShareId -> reportedShare = id.value } },
                onSharingRules = rulesWindow?.let { { isReadingRules = true } },
            ),
        )
        // Over the whole screen, as the tapped row can be anywhere in the list.
        if (imported.isLoading && imported.countryGradingScales.isNotEmpty() && imported.displayedGradeScaleDTO == null) {
            LoadingContent()
        }
    }
    if (imported.openFailed) {
        OpenFailedDialog(onDismiss = { importViewModel.sendCommand(ImportCommand.DismissImportDialog) })
    }
    reportedShare?.takeIf { it == previewed }?.let { shareId ->
        reportWindow?.invoke(place.part, shareId) { reportedShare = null }
    }
    SharingRulesStep(
        rulesWindow = rulesWindow,
        isAwaited = shared.awaitingRules != null,
        isReading = isReadingRules,
        onCommand = sharedViewModel::sendCommand,
        onCloseReading = { isReadingRules = false },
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

private val SharedType.part: ImportPart
    get() = when (this) {
        SharedType.GradeScales -> ImportPart.GradeScales
        SharedType.Rubrics -> ImportPart.Rubrics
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
