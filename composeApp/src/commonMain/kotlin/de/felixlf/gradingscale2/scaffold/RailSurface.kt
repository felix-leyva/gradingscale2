package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.isDarkTitleShown
import de.felixlf.gradingscale2.theme.rubricColors

internal val RailBorderWidth = 1.dp

/** A rail that is exactly [width] wide, border included. The colour also fills the [startInsets] beside it. */
@Composable
internal fun RailSurface(
    width: Dp,
    containerColor: Color,
    startInsets: WindowInsets,
    modifier: Modifier = Modifier,
    contentColor: Color = contentColorFor(containerColor),
    content: @Composable () -> Unit,
) {
    val verticalInsets = NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Vertical)
    Surface(color = containerColor, contentColor = contentColor, modifier = modifier.fillMaxHeight()) {
        Row(modifier = Modifier.titleColorUnderStatusBar().windowInsetsPadding(startInsets).width(width)) {
            Box(modifier = Modifier.width(width - RailBorderWidth).windowInsetsPadding(verticalInsets)) {
                content()
            }
            // Starts below the status bar: at full height the line runs through the clock.
            VerticalDivider(
                modifier = Modifier.windowInsetsPadding(verticalInsets.only(WindowInsetsSides.Top)),
                thickness = RailBorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

/**
 * While an editing title is shown, the system's icons are light in the whole window, so the clock over a light rail could
 * not be read. The strip under the status bar then continues the title. Without a status bar it has no height.
 */
@Composable
private fun Modifier.titleColorUnderStatusBar(): Modifier {
    if (!isDarkTitleShown()) return this
    val color = MaterialTheme.rubricColors.editing.container
    val systemBars = NavigationRailDefaults.windowInsets
    return drawWithContent {
        drawContent()
        drawRect(color = color, size = size.copy(height = systemBars.getTop(this).toFloat()))
    }
}
