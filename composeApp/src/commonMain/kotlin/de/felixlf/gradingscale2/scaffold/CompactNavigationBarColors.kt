package de.felixlf.gradingscale2.scaffold

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The item colours of the navigation bar and the rail. [selected] is for what lies on the [indicator]; [selectedLabel]
 * for the lit label below it, which lies on the container.
 */
@Immutable
internal data class CompactNavigationBarColors(
    val selected: Color,
    val indicator: Color,
    val unselected: Color,
    val selectedLabel: Color = selected,
)

@Composable
internal fun compactNavigationBarColors(): CompactNavigationBarColors = CompactNavigationBarColors(
    selected = MaterialTheme.colorScheme.onPrimaryContainer,
    indicator = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
    unselected = MaterialTheme.colorScheme.onSurfaceVariant,
)
