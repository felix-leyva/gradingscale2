package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Phone bottom sheet or desktop dialog around a stateless body: one wrapper so every form and confirmation gets the
 * same window on each layout. Scrim, drag, Back and Esc all mean [onDismissRequest]. Windows do not render in
 * previews; the bodies have their own.
 *
 * [maxWidth] defaults to the 440 dp every rubric dialog uses. The platform default dialog width caps wider content
 * (skiko: 580 / 440 / 320 dp by window size), so only a wider [maxWidth] opts out of it; the default keeps the plain
 * Dialog call, which leaves every existing dialog unchanged.
 */
@Composable
fun AdaptiveModal(
    layout: AdaptiveLayout,
    onDismissRequest: () -> Unit,
    maxWidth: Dp = AppSheetDefaults.DialogMaxWidth,
    content: @Composable () -> Unit,
) {
    when (layout) {
        AdaptiveLayout.Desktop -> DesktopDialog(onDismissRequest = onDismissRequest, maxWidth = maxWidth, content = content)
        AdaptiveLayout.Phone -> AppModalBottomSheet(onDismissRequest = onDismissRequest) {
            content()
        }
    }
}

@Composable
private fun DesktopDialog(onDismissRequest: () -> Unit, maxWidth: Dp, content: @Composable () -> Unit) {
    if (maxWidth > AppSheetDefaults.DialogMaxWidth) {
        Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            DialogSurface(modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = maxWidth), content = content)
        }
    } else {
        Dialog(onDismissRequest = onDismissRequest) {
            DialogSurface(modifier = Modifier.widthIn(max = maxWidth), content = content)
        }
    }
}

@Composable
private fun DialogSurface(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        content = content,
    )
}
