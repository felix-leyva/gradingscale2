package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Material 3's own defaults for a modal sheet, which it does not publish.
private val POSITIONAL_THRESHOLD = 56.dp
private val VELOCITY_THRESHOLD = 125.dp

/**
 * The one phone sheet window of the app. Exists so the §11 rule "max. height = screen − 24 dp, scroll inside" is
 * enforced in one place instead of copies of ModalBottomSheet arguments in every feature; bodies stay Stateless and
 * previewable, and must scroll themselves (or be a lazy list). [topInset] is clamped to at least 24 dp; boards that
 * stop lower (descriptor sheet, 40 dp) pass more. [containerColor] and [dragHandle] stay explicit because sheets
 * differ on purpose (weights: surfaceContainer; share: M3's default handle over pie gaps painted in
 * surfaceContainerLow). Windows do not render in previews.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = AppSheetDefaults.MinTopInset,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.padding(top = maxOf(topInset, AppSheetDefaults.MinTopInset)),
        sheetState = rememberSheetStateOpenedAnew(),
        containerColor = containerColor,
        dragHandle = dragHandle,
        content = content,
    )
}

/**
 * Not saved on purpose (rememberModalBottomSheetState is): a sheet restored after the system stopped the app starts
 * expanded, before its content has loaded. When the content then grew, the sheet kept its old position on Android, with
 * its lowest button cut off and no scrim. Sliding in again always ends at the height of the content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberSheetStateOpenedAnew(): SheetState {
    val density = LocalDensity.current
    return remember(density) {
        SheetState(
            skipPartiallyExpanded = true,
            positionalThreshold = { with(density) { POSITIONAL_THRESHOLD.toPx() } },
            velocityThreshold = { with(density) { VELOCITY_THRESHOLD.toPx() } },
        )
    }
}
