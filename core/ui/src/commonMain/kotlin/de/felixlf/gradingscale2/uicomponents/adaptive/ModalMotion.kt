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
import kotlinx.coroutines.flow.first
import kotlin.math.abs

/** As Material: within half a pixel the sheet has arrived. */
private const val ARRIVED_WITHIN_PX = 0.5f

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
     * Returns when nothing moves, also because the sheet is gone: the caller must know by itself whether it was dismissed.
     * Looks again a frame later, because a sheet starts to slide only after the event that closes it. Needs a frame clock.
     */
    suspend fun awaitRest() {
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
