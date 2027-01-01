package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.StatusBarIcons
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalScreenReaderTurn
import de.felixlf.gradingscale2.uicomponents.screenreader.rememberScreenReaderTurn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Longer than the gap between two frames, so a keyboard that slides in or out counts as one change of height. */
private const val HEIGHT_SETTLED_MILLIS = 100L

/** Instead of the handle, so that the content does not touch the round corners. */
private val SPACE_WITHOUT_HANDLE = 8.dp

private val POSITIONAL_THRESHOLD = 56.dp
private val VELOCITY_THRESHOLD = 125.dp

/**
 * The one phone sheet window of the app. Exists so the §11 rule "max. height = screen − 24 dp, scroll inside" is
 * enforced in one place instead of copies of ModalBottomSheet arguments in every feature; bodies stay Stateless and
 * previewable, and must scroll themselves (or be a lazy list). [topInset] is clamped to at least 24 dp; boards that
 * stop lower (descriptor sheet, 40 dp) pass more. The sheet also stays below a status bar that is higher than that (camera
 * cutout): the clock must never lie on the sheet, whose colour can be the opposite of the title behind it. On a phone on
 * its side it also stays beside the system buttons and the cutout: Material only cares for top and bottom, and the buttons
 * take the taps, so × would leave the app.
 * [containerColor] and [dragHandle] stay explicit because sheets differ on purpose (weights: surfaceContainer; share: M3's
 * default handle over pie gaps painted in surfaceContainerLow). The status bar icons follow the screen behind the
 * sheet ([StatusBarIcons]). Windows do not render in previews.
 *
 * While the keyboard leaves no room ([KeyboardRoom]) the handle goes, [topInset] is the minimum again, and a tap beside
 * the fields closes the keyboard.
 *
 * The sheet slides in, except where it replaces another window ([LocalWindowTakeover]).
 *
 * [onDismissRequest] comes only after the sheet has slid out. A caller that must know earlier passes a [motion].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = AppSheetDefaults.MinTopInset,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    motion: ModalMotion? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // One that replaces a window is open from the start: sliding in, it would show the screen behind.
    val sheetState = if (rememberTakesOver()) rememberOpenSheetState() else rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var height by remember { mutableIntStateOf(0) }
    var isDismissed by remember { mutableStateOf(false) }
    KeepSheetAtItsHeight(sheetState = sheetState, height = height, openOffset = motion?.openOffset, isDismissed = { isDismissed })
    motion?.Follow(sheetState)
    val keyboardOfWindow = WindowInsets.ime
    // Reported from inside the sheet, because the window behind may know nothing of a keyboard that belongs to the sheet.
    var room by remember { mutableStateOf(KeyboardRoom.Full) }
    val isFull = room == KeyboardRoom.Full
    ModalBottomSheet(
        onDismissRequest = {
            isDismissed = true
            onDismissRequest()
        },
        modifier = modifier
            .windowInsetsPadding(sheetInsets(if (isFull) topInset else AppSheetDefaults.MinTopInset))
            .onSizeChanged { height = it.height }
            .then(motion?.run { Modifier.recordOpenOffset() } ?: Modifier),
        sheetState = sheetState,
        containerColor = containerColor,
        dragHandle = dragHandle.takeIf { isFull },
    ) {
        StatusBarIcons()
        val screenReaderTurn = rememberScreenReaderTurn()
        CompositionLocalProvider(LocalKeyboardOfWindow provides keyboardOfWindow, LocalScreenReaderTurn provides screenReaderTurn) {
            val roomInSheet = currentKeyboardRoom()
            SideEffect { room = roomInSheet }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(screenReaderTurn?.run { Modifier.watchFocus() } ?: Modifier)
                    .closeKeyboardOnTap(roomInSheet)
                    .padding(top = if (dragHandle == null || isFull) 0.dp else SPACE_WITHOUT_HANDLE),
                content = content,
            )
        }
    }
}

/** Material offers no sheet that starts open. The thresholds are its defaults, which it keeps to itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberOpenSheetState(): SheetState {
    // No key: a new state after a change of density would open a closing sheet again. Material keeps its own state too.
    val density by rememberUpdatedState(LocalDensity.current)
    return remember {
        SheetState(
            skipPartiallyExpanded = true,
            positionalThreshold = { with(density) { POSITIONAL_THRESHOLD.toPx() } },
            velocityThreshold = { with(density) { VELOCITY_THRESHOLD.toPx() } },
            initialValue = SheetValue.Expanded,
        )
    }
}

/** Around the sheet, not inside it: where a wide window leaves room beside the sheet, its content needs no empty strip. */
@Composable
private fun sheetInsets(topInset: Dp): WindowInsets = WindowInsets.statusBars
    .union(WindowInsets(top = maxOf(topInset, AppSheetDefaults.MinTopInset)))
    .union(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

/**
 * Material 3 drops a change of height that arrives in the moment its opening animation ends: the sheet stays where it
 * was, with its lowest button cut off and no scrim. It happens when the content loads late, for example after the system
 * stopped the app. So once the height has settled, an open sheet is sent to its position again; mostly it is there.
 * The [openOffset] of a watched sheet also changes with the window alone; nobody may wait for a sheet left beside its place.
 *
 * Material calls a sheet hidden until its opening has ended in the right place, so a sheet left beside it stays "hidden"
 * although it can be seen. Only [isDismissed] tells it from a sheet that was closed, which must not come back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeepSheetAtItsHeight(sheetState: SheetState, height: Int, openOffset: Int?, isDismissed: () -> Boolean) {
    LaunchedEffect(sheetState, height, openOffset) {
        delay(HEIGHT_SETTLED_MILLIS)
        snapshotFlow { sheetState.isAnimationRunning }.first { isRunning -> !isRunning }
        val wasLeftWhileOpening = !isDismissed() && sheetState.hasExpandedState
        if (sheetState.currentValue != SheetValue.Hidden || wasLeftWhileOpening) sheetState.show()
    }
}
