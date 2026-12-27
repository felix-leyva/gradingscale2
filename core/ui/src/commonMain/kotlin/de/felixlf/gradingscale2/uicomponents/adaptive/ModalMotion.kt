package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

/** As Material: within half a pixel the sheet has arrived. */
private const val ARRIVED_WITHIN_PX = 0.5f

/** Far longer than a sheet needs to slide in and to be put right, so only a finger that holds it lasts longer. */
private val LONGEST_WAIT = 5.seconds

/**
 * Tells a window whether its sheet is on the move. A sheet asks to be dismissed only after it has slid out, so until then
 * [isMoving] is the only sign that the teacher is closing it. Call [awaitRest] before anything that cannot be undone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
class ModalMotion {
    private var sheet by mutableStateOf<SheetState?>(null)

    /** Where the open sheet stands. Material keeps it to itself and hides a short drag, which can still end as a swipe out. */
    internal var openOffset by mutableStateOf<Int?>(null)
        private set

    /**
     * True while the sheet slides in or out, or is held away from its place. It ends when the sheet stands open, also after a
     * swipe that returned, or when the sheet is gone. Always false for a dialog, which asks at once. Observable.
     */
    val isMoving: Boolean get() = sheet?.standsAt(openOffset) == false

    /**
     * True as soon as nothing moves, also because the sheet is gone: the caller must know by itself whether it was dismissed.
     * False if that takes too long: then nobody can tell whether the sheet is closing, and the caller must not go on, but
     * must not stay blocked either. Needs a frame clock. Not `withTimeout`, which ignores the clock of Compose tests.
     */
    suspend fun awaitRest(): Boolean = merge(
        flow {
            awaitStanding()
            emit(true)
        },
        flow {
            delay(LONGEST_WAIT)
            emit(false)
        },
    ).first()

    /** Looks again a frame later, because a sheet starts to slide only after the event that closes it. */
    private suspend fun awaitStanding() {
        do {
            snapshotFlow { isMoving }.first { isMoving -> !isMoving }
            withFrameNanos {}
        } while (isMoving)
    }

    private fun SheetState.standsAt(offset: Int?): Boolean =
        offset != null && currentValue == SheetValue.Expanded && !isAnimationRunning && abs(requireOffset() - offset) <= ARRIVED_WITHIN_PX

    @Composable
    internal fun Follow(sheetState: SheetState) {
        DisposableEffect(this, sheetState) {
            sheet = sheetState
            onDispose { sheet = null }
        }
    }

    /** Must see the height limits and the size that Material sees: the last of the modifiers handed to the sheet. */
    internal fun Modifier.recordOpenOffset(): Modifier = layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        openOffset = maxOf(0, constraints.maxHeight - placeable.height)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
