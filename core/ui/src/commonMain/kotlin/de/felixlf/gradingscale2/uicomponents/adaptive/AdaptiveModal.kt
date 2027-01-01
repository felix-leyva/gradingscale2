package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalScreenReaderTurn
import de.felixlf.gradingscale2.uicomponents.screenreader.rememberScreenReaderTurn

/**
 * A wide dialog keeps this margin to every window edge, so a tall one (Add students) stops short of the window like the
 * canvas (max-height: 100vh − 48px) instead of touching its top and bottom.
 */
private val WIDE_DIALOG_WINDOW_MARGIN = 24.dp

/**
 * Phone bottom sheet or desktop dialog around a stateless body: one wrapper so every form and confirmation gets the
 * same window on each layout. Scrim, drag, Back and Esc all mean [onDismissRequest]. Windows do not render in
 * previews; the bodies have their own.
 *
 * [maxWidth] defaults to the 440 dp every rubric dialog uses. The platform default dialog width caps wider content
 * (skiko: 580 / 440 / 320 dp by window size), so only a wider [maxWidth] opts out of it; the default keeps the plain
 * Dialog call, which leaves every existing dialog unchanged.
 *
 * [motion] tells whether the sheet is on its way out, long before [onDismissRequest].
 */
@Composable
fun AdaptiveModal(
    layout: AdaptiveLayout,
    onDismissRequest: () -> Unit,
    maxWidth: Dp = AppSheetDefaults.DialogMaxWidth,
    motion: ModalMotion? = null,
    content: @Composable () -> Unit,
) {
    when (layout) {
        AdaptiveLayout.Desktop -> DesktopDialog(onDismissRequest = onDismissRequest, maxWidth = maxWidth, content = content)
        AdaptiveLayout.Phone -> AppModalBottomSheet(onDismissRequest = onDismissRequest, motion = motion) {
            content()
        }
    }
}

@Composable
private fun DesktopDialog(onDismissRequest: () -> Unit, maxWidth: Dp, content: @Composable () -> Unit) {
    // A dialog comes in as every dialog does; the window that it replaces only has to hear that it is there.
    rememberTakesOver()
    if (maxWidth > AppSheetDefaults.DialogMaxWidth) {
        Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            DialogSurface(modifier = Modifier.padding(WIDE_DIALOG_WINDOW_MARGIN).widthIn(max = maxWidth), content = content)
        }
    } else {
        Dialog(onDismissRequest = onDismissRequest) {
            DialogSurface(modifier = Modifier.widthIn(max = maxWidth), content = content)
        }
    }
}

@Composable
private fun DialogSurface(modifier: Modifier, content: @Composable () -> Unit) {
    val screenReaderTurn = rememberScreenReaderTurn()
    Surface(
        modifier = modifier.then(screenReaderTurn?.run { Modifier.watchFocus() } ?: Modifier),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        CompositionLocalProvider(LocalScreenReaderTurn provides screenReaderTurn, content = content)
    }
}
