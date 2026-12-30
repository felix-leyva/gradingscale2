package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalScreenReaderTurn
import de.felixlf.gradingscale2.uicomponents.screenreader.rememberScreenReaderTurn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.stringResource

private val CUT_OUT_ROOM = 4.dp
private val CUT_OUT_TOP_ROOM = 8.dp

/** The keyboard and a dragged window change the height with every frame: scrolling waits until they rest. */
private const val WINDOW_RESTED_MILLIS = 200L

/**
 * Shows [next] as soon as its element is in view, and until then the mark before it. The keyboard of the screen closes first,
 * and the focus stays in the bubble.
 */
@Composable
internal fun ActiveCoachMark(
    next: ShownCoachMark,
    anchors: CoachMarkAnchors,
    layerInRoot: () -> Rect,
    onNext: (step: Int) -> Unit,
    onClose: () -> Unit,
) {
    val shown = shownOnceInView(next, anchors, layerInRoot)
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(focusManager) { focusManager.clearFocus(force = true) }

    val turn = rememberScreenReaderTurn()
    CompositionLocalProvider(LocalScreenReaderTurn provides turn) {
        CoachMarkOverlay(
            modifier = (turn?.run { Modifier.watchFocus() } ?: Modifier)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            cutOut = { shown?.let { anchors.cutOut(it.mark.target, layerInRoot(), density) } },
        ) {
            shown?.let {
                key(it.step) { FocusedBubble(it, takesFocus = turn == null, onNext = { onNext(it.step) }, onClose = onClose) }
            }
        }
    }
}

@Composable
private fun shownOnceInView(next: ShownCoachMark, anchors: CoachMarkAnchors, layerInRoot: () -> Rect): ShownCoachMark? {
    var shown by remember { mutableStateOf<ShownCoachMark?>(null) }
    val keyboard by rememberUpdatedState(WindowInsets.ime)
    val density by rememberUpdatedState(LocalDensity.current)
    LaunchedEffect(next, anchors) {
        snapshotFlow { roomAbove(keyboard.getBottom(density), layerInRoot().size) }.collectLatest {
            if (shown == next) delay(WINDOW_RESTED_MILLIS)
            anchors.bringIntoView(next.mark.target)
            shown = next
        }
    }
    return shown
}

private fun roomAbove(keyboardHeight: Int, layer: Size) = Size(layer.width, layer.height - keyboardHeight)

private fun CoachMarkAnchors.cutOut(target: CoachMarkTarget, layerInRoot: Rect, density: Density): Rect? = with(density) {
    boundsInRoot(target)?.let { coachMarkCutOut(it, layerInRoot, CUT_OUT_ROOM.toPx(), CUT_OUT_TOP_ROOM.toPx()) }
}

/** [takesFocus] is off with a screen reader, which takes the focus itself, to the sentence. */
@Composable
private fun FocusedBubble(shown: ShownCoachMark, takesFocus: Boolean, onNext: () -> Unit, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    if (takesFocus) LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    Box(
        // Not focusable(): that would be one more stop for a screen reader.
        modifier = if (takesFocus) Modifier.focusRequester(focusRequester).focusTarget() else Modifier,
        propagateMinConstraints = true,
    ) {
        CoachMarkBubble(stringResource(shown.mark.text), shown.step, shown.stepCount, onNext, onClose)
    }
}
