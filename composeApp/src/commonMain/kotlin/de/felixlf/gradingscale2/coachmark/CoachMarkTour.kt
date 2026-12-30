package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.uimodel.UIModel
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCase
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCase
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which help mark shows: by itself at the first visit of a screen, and again when its "?" is pressed. */
internal class CoachMarkTour(
    override val scope: CoroutineScope,
    getSeenCoachMarks: GetSeenCoachMarksUseCase,
    private val setCoachMarksSeen: SetCoachMarksSeenUseCase,
) : UIModel<CoachMarkUIState, CoachMarkCommand> {
    /** Null until it is read. If it cannot be read, all count as seen: better no marks than the same ones at every start. */
    private val seenScreens: StateFlow<ImmutableSet<CoachMarkScreen>?> = getSeenCoachMarks()
        .map<ImmutableSet<CoachMarkScreen>, ImmutableSet<CoachMarkScreen>?> { it }
        .catch { emit(CoachMarkScreen.entries.toImmutableSet()) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val progress = MutableStateFlow(CoachMarkProgress())

    override val uiState: StateFlow<CoachMarkUIState> = combine(seenScreens, progress) { seen, current ->
        CoachMarkUIState(activeMark(seen, current))
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), CoachMarkUIState())

    override fun sendCommand(command: CoachMarkCommand) = when (command) {
        is CoachMarkCommand.ShowScreen -> progress.update { it.showing(command.screen) }
        is CoachMarkCommand.Replay -> replay(command.screen)
        is CoachMarkCommand.Next -> goOn(command.fromStep)
        CoachMarkCommand.Close -> close()
    }

    /** Only for the screen on top: the elements of another one are not there. */
    private fun replay(screen: CoachMarkScreen) = progress.update {
        if (it.shownScreen == screen) it.copy(step = 0, isReplay = true) else it
    }

    private fun goOn(fromStep: Int) {
        val active = activeMark(seenScreens.value, progress.value)?.takeIf { it.step == fromStep } ?: return
        if (active.isLast) close() else progress.update { it.copy(step = fromStep + 1) }
    }

    private fun close() {
        val screen = activeMark(seenScreens.value, progress.value)?.screen ?: return
        progress.update { it.closing(screen) }
        val isStored = seenScreens.value?.contains(screen) == true
        if (!isStored) scope.launch { withContext(NonCancellable) { setCoachMarksSeen(screen) } }
    }

    private fun activeMark(seen: ImmutableSet<CoachMarkScreen>?, progress: CoachMarkProgress): ActiveCoachMark? {
        val screen = progress.shownScreen ?: return null
        val isFirstVisit = seen != null && screen !in seen && screen !in progress.closed
        return if (isFirstVisit || progress.isReplay) {
            ActiveCoachMark(screen, progress.step, coachMarksOf(screen).size)
        } else {
            null
        }
    }
}
