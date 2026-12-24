package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows the name of an item without a label: above it in a bar, beside it in a rail. The Box carries the [modifier],
 * because TooltipBox puts its own one on an inner node, not on the item's place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NavigationTooltip(
    text: String,
    isAboveItem: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val position = if (isAboveItem) TooltipAnchorPosition.Above else TooltipAnchorPosition.End
    Box(modifier = modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(position),
            tooltip = { PlainTooltip { Text(text) } },
            state = rememberTooltipState(),
            content = content,
        )
    }
}
