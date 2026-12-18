package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_move_down
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_move_up
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_reorder_cd
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * UI-mechanics reorder handle owning [MutableInteractionSource], keyboard arrow reordering, and pointer drag gestures,
 * delegating visual rendering to [CriteriaDragHandleContent].
 */
@Composable
internal fun CriteriaDragHandle(
    dragKey: String,
    displayName: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    callbacks: CriteriaDragCallbacks,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestCanMoveUp by rememberUpdatedState(canMoveUp)
    val latestCanMoveDown by rememberUpdatedState(canMoveDown)

    val reorderLabel = stringResource(Res.string.rubric_criteria_reorder_cd, displayName)
    val moveUpLabel = stringResource(Res.string.rubric_criteria_move_up)
    val moveDownLabel = stringResource(Res.string.rubric_criteria_move_down)

    CriteriaDragHandleContent(
        isFocused = isFocused,
        modifier = modifier
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
                handleDragKeyEvent(
                    keyEvent = keyEvent,
                    canMoveUp = latestCanMoveUp,
                    canMoveDown = latestCanMoveDown,
                    onMoveUp = latestCallbacks.onMoveUp,
                    onMoveDown = latestCallbacks.onMoveDown,
                )
            }
            .pointerInput(dragKey) {
                detectDragGestures(
                    onDragStart = { latestCallbacks.onDragStart() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestCallbacks.onDragDelta(dragAmount.y)
                    },
                    onDragEnd = { latestCallbacks.onDragEnd() },
                    onDragCancel = { latestCallbacks.onDragCancel() },
                )
            }
            .semantics {
                contentDescription = reorderLabel
                customActions = buildReorderAccessibilityActions(
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    moveUpLabel = moveUpLabel,
                    moveDownLabel = moveDownLabel,
                    onMoveUp = { latestCallbacks.onMoveUp() },
                    onMoveDown = { latestCallbacks.onMoveDown() },
                )
            },
    )
}

/**
 * Stateless visual representation of the drag grip and its keyboard focus ring.
 */
@Composable
internal fun CriteriaDragHandleContent(
    isFocused: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusShape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .width(28.dp)
            .heightIn(min = 44.dp)
            .clip(focusShape)
            .background(
                if (isFocused) colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent,
            )
            .then(
                if (isFocused) {
                    Modifier.border(width = 2.dp, color = colorScheme.primary, shape = focusShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (isFocused) colorScheme.primary else colorScheme.onSurfaceVariant,
        )
    }
}

private fun handleDragKeyEvent(
    keyEvent: KeyEvent,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
): Boolean {
    if (keyEvent.type != KeyEventType.KeyDown) return false
    return when (keyEvent.key) {
        Key.DirectionUp -> if (canMoveUp) {
            onMoveUp()
            true
        } else {
            false
        }
        Key.DirectionDown -> if (canMoveDown) {
            onMoveDown()
            true
        } else {
            false
        }
        else -> false
    }
}

private fun buildReorderAccessibilityActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    moveUpLabel: String,
    moveDownLabel: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
): List<CustomAccessibilityAction> = buildList {
    if (canMoveUp) {
        add(
            CustomAccessibilityAction(label = moveUpLabel) {
                onMoveUp()
                true
            },
        )
    }
    if (canMoveDown) {
        add(
            CustomAccessibilityAction(label = moveDownLabel) {
                onMoveDown()
                true
            },
        )
    }
}

@Preview
@Composable
private fun CriteriaDragHandleLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriteriaDragHandleContent(isFocused = false, modifier = Modifier.padding(4.dp))
    }
}

@Preview
@Composable
private fun CriteriaDragHandleFocusedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriteriaDragHandleContent(isFocused = true, modifier = Modifier.padding(4.dp))
    }
}
