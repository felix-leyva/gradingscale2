package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.hypot

private val PHONE_DONUT_SIZE = 200.dp
private val DESKTOP_DONUT_SIZE = 240.dp
private val MIN_HANDLE_TOUCH_RADIUS = 24.dp

/**
 * Interactive sibling-weights donut chart. Handles sit only between adjacent unlocked siblings
 * (`0 until size - 1`); dragging one rebalances only that adjacent pair while preserving the sum.
 */
@Composable
internal fun WeightsDonutChart(
    uiState: WeightsEditorUIState,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    val chartSize = if (isCompact) PHONE_DONUT_SIZE else DESKTOP_DONUT_SIZE
    val rubricColors = MaterialTheme.rubricColors
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val handleStrokeColor = MaterialTheme.colorScheme.onSurface
    val description = weightsEditorDonutDescription(uiState.items)
    val focusedItem = uiState.items.getOrNull(uiState.focusedIndex)

    // Keep pointerInput keyed on Unit so an active handle drag never cancels when weights update.
    val currentItems by rememberUpdatedState(uiState.items)
    val currentHandles by rememberUpdatedState(uiState.handles)
    val currentIsCompact by rememberUpdatedState(isCompact)
    val currentOnCommand by rememberUpdatedState(onCommand)

    Box(modifier = modifier.size(chartSize), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    handleDonutGestures(
                        itemsProvider = { currentItems },
                        handlesProvider = { currentHandles },
                        isCompactProvider = { currentIsCompact },
                        onCommandProvider = { currentOnCommand },
                    )
                },
        ) {
            val geometry = WeightsDonutGeometry.forSize(minOf(size.width, size.height), isCompact)
            drawWeightsDonut(
                scope = uiState.scope,
                items = uiState.items,
                handles = uiState.handles,
                geometry = geometry,
                rubricColors = rubricColors,
                trackColor = trackColor,
                handleStrokeColor = handleStrokeColor,
            )
        }
        if (focusedItem != null) {
            WeightsDonutCenterLabel(
                name = focusedItem.name,
                percent = focusedItem.displayPercent,
                isCompact = isCompact,
            )
        }
    }
}

private suspend fun PointerInputScope.handleDonutGestures(
    itemsProvider: () -> ImmutableList<WeightsEditorItemState>,
    handlesProvider: () -> ImmutableList<WeightsDonutHandle>,
    isCompactProvider: () -> Boolean,
    onCommandProvider: () -> (WeightsEditorCommand) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val startDx = down.position.x - centerX
        val startDy = down.position.y - centerY
        val geometry = WeightsDonutGeometry.forSize(minOf(size.width, size.height).toFloat(), isCompactProvider())
        val touchSlopPx = maxOf(0f, MIN_HANDLE_TOUCH_RADIUS.toPx() - geometry.handleRadius)
        val activeHandle = WeightsDonutHitTester.handleAt(handlesProvider(), geometry, startDx, startDy, touchSlopPx)

        if (activeHandle != null) {
            down.consume()
            onCommandProvider()(WeightsEditorCommand.FocusCriterion(activeHandle.leftIndex))
            trackHandleDrag(down.id, activeHandle, centerX, centerY, onCommandProvider)
        } else {
            trackSliceTap(down.id, startDx, startDy, down.position, geometry, itemsProvider, onCommandProvider)
        }
    }
}

private suspend fun AwaitPointerEventScope.trackHandleDrag(
    pointerId: PointerId,
    handle: WeightsDonutHandle,
    centerX: Float,
    centerY: Float,
    onCommandProvider: () -> (WeightsEditorCommand) -> Unit,
) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { pointerChange -> pointerChange.id == pointerId } ?: break
        if (!change.pressed) {
            change.consume()
            break
        }
        change.consume()
        val targetFraction = WeightsDonutHitTester.circleFraction(
            dx = change.position.x - centerX,
            dy = change.position.y - centerY,
        )
        onCommandProvider()(WeightsEditorCommand.DragHandle(handle = handle, targetFraction = targetFraction))
    }
}

private suspend fun AwaitPointerEventScope.trackSliceTap(
    pointerId: PointerId,
    startDx: Float,
    startDy: Float,
    startPosition: Offset,
    geometry: WeightsDonutGeometry,
    itemsProvider: () -> ImmutableList<WeightsEditorItemState>,
    onCommandProvider: () -> (WeightsEditorCommand) -> Unit,
) {
    val maxTapMove = viewConfiguration.touchSlop
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { pointerChange -> pointerChange.id == pointerId } ?: break
        if (!change.pressed) {
            val moved = hypot(change.position.x - startPosition.x, change.position.y - startPosition.y)
            if (!change.isConsumed && moved <= maxTapMove) {
                val weights = itemsProvider().map { item -> item.weight }.toImmutableList()
                WeightsDonutHitTester.sliceAt(weights, geometry, startDx, startDy)?.let { index ->
                    onCommandProvider()(WeightsEditorCommand.FocusCriterion(index))
                }
            }
            break
        }
    }
}

@Preview(name = "Donut Phone Light")
@Composable
private fun WeightsDonutChartPhoneLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutChart(uiState = WeightsEditorPreviewData.defaultMain, isCompact = true)
    }
}

@Preview(name = "Donut Desktop Dark")
@Composable
private fun WeightsDonutChartDesktopDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutChart(uiState = WeightsEditorPreviewData.lockedWithError, isCompact = false)
    }
}
