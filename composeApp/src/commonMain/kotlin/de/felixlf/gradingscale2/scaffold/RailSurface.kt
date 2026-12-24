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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
        Row(modifier = Modifier.windowInsetsPadding(startInsets).width(width)) {
            Box(modifier = Modifier.width(width - RailBorderWidth).windowInsetsPadding(verticalInsets)) {
                content()
            }
            VerticalDivider(thickness = RailBorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
