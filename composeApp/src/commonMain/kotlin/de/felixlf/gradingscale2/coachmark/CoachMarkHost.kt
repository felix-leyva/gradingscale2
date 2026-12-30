package de.felixlf.gradingscale2.coachmark

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCase
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCase
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkAnchors
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkLayer
import de.felixlf.gradingscale2.uicomponents.coachmark.LocalCoachMarks
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import org.koin.compose.koinInject

/**
 * The help marks of the whole app. It stands around the navigation and not in a screen, because marks explain the navigation
 * too and must cover all of the window.
 */
@Composable
internal fun CoachMarkHost(appNavController: AppNavController, content: @Composable () -> Unit) {
    val tour = rememberCoachMarkTour()
    val coachMarks = remember(tour) { TourCoachMarks(tour) }
    val uiState by tour.uiState.collectAsStateWithLifecycle()
    val readyScreen by remember(appNavController, coachMarks) {
        derivedStateOf { coachMarkScreenOf(appNavController.current)?.takeIf(coachMarks.anchors::arePlaced) }
    }
    LaunchedEffect(tour, readyScreen) { tour.sendCommand(CoachMarkCommand.ShowScreen(readyScreen)) }
    // The tour hears of the screen one frame later: its mark must not stand over another screen until then.
    val active = uiState.active?.takeIf { it.screen == readyScreen }

    CompositionLocalProvider(LocalCoachMarks provides coachMarks) {
        CoachMarkLayer(
            mark = active?.let { coachMarksOf(it.screen)[it.step] },
            step = active?.step ?: 0,
            stepCount = active?.stepCount ?: 0,
            anchors = coachMarks.anchors,
            onNext = { step -> tour.sendCommand(CoachMarkCommand.Next(step)) },
            onClose = { tour.sendCommand(CoachMarkCommand.Close) },
            content = content,
        )
    }
    if (active != null) CloseOnBack { tour.sendCommand(CoachMarkCommand.Close) }
}

@Composable
private fun rememberCoachMarkTour(): CoachMarkTour {
    val scope = rememberCoroutineScope()
    val getSeenCoachMarks = koinInject<GetSeenCoachMarksUseCase>()
    val setCoachMarksSeen = koinInject<SetCoachMarksSeenUseCase>()
    return remember(scope, getSeenCoachMarks, setCoachMarksSeen) { CoachMarkTour(scope, getSeenCoachMarks, setCoachMarksSeen) }
}

private fun CoachMarkAnchors.arePlaced(screen: CoachMarkScreen): Boolean = coachMarksOf(screen).all { isPlaced(it.target) }

/** Only in the composition while a mark shows: the handler that came last is asked first, before those of the screens. */
@Composable
private fun CloseOnBack(onClose: () -> Unit) = NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = true,
    onBackCancelled = {},
    onBackCompleted = onClose,
)
