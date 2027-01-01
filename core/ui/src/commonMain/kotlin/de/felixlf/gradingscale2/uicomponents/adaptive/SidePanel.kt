package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import de.felixlf.gradingscale2.theme.AppTheme

private val PANEL_MAX_WIDTH = 420.dp
private val PANEL_START_GAP = 8.dp
private val PANEL_MARGIN = 12.dp

/**
 * A panel at the bottom beside the navigation rail, [railWidth] wide, for windows which have one. It is modal: Esc, Back and
 * a click outside mean [onDismissRequest], the focus moves into it and is back where it was afterwards. It draws no scrim
 * and does not animate. [title] is what a screen reader announces; [content] scrolls itself. Windows do not render in
 * previews, so the look is [SidePanelSurface].
 */
@Composable
fun SidePanel(
    onDismissRequest: () -> Unit,
    railWidth: Dp,
    title: String,
    content: @Composable () -> Unit,
) {
    // Where it replaces a window, that one may close now.
    rememberTakesOver()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val startInset = with(density) {
        val pixels = if (layoutDirection == LayoutDirection.Ltr) {
            insets.getLeft(this, layoutDirection)
        } else {
            insets.getRight(this, layoutDirection)
        }
        pixels.toDp()
    }
    val topInset = with(density) { insets.getTop(this).toDp() }
    val bottomInset = with(density) { insets.getBottom(this).toDp() }
    val start = startInset + railWidth + PANEL_START_GAP
    val bottom = bottomInset + PANEL_MARGIN
    val width = min(PANEL_MAX_WIDTH, currentWindowWidth() - start - PANEL_START_GAP)
    val maxHeight = currentWindowHeight() - topInset - PANEL_MARGIN - bottom
    val position = with(density) { remember(start, bottom) { SidePanelPosition(start.roundToPx(), bottom.roundToPx()) } }
    val focusRequester = remember { FocusRequester() }

    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        SidePanelSurface(
            title = title,
            modifier = Modifier.width(width).heightIn(max = maxHeight).focusRequester(focusRequester).focusable(),
            content = content,
        )
        LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    }
}

@Composable
fun SidePanelSurface(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.semantics {
            paneTitle = title
            isTraversalGroup = true
        },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
    ) {
        Box { content() }
    }
}

private class SidePanelPosition(private val start: Int, private val bottom: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) start else windowSize.width - start - popupContentSize.width
        return IntOffset(x = x, y = (windowSize.height - bottom - popupContentSize.height).coerceAtLeast(0))
    }
}

@Preview(widthDp = 440)
@Composable
private fun SidePanelSurfacePreview() = AppTheme(darkTheme = false) {
    SidePanelSurface(title = "Panel", modifier = Modifier.width(PANEL_MAX_WIDTH)) {
        Box(Modifier.heightIn(min = 120.dp))
    }
}
