package de.felixlf.gradingscale2.scaffold

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The bar and rail item colours of AppNavigationSuite, shared with the compact phone bar. */
@Immutable
internal data class CompactNavigationBarColors(
    val selected: Color,
    val indicator: Color,
    val unselected: Color,
)

/** The same colours as the rail's and drawer's items (AppNavigationSuite's appNavigationItemColors). */
@Composable
internal fun compactNavigationBarColors(): CompactNavigationBarColors = CompactNavigationBarColors(
    selected = MaterialTheme.colorScheme.onPrimaryContainer,
    indicator = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
    unselected = MaterialTheme.colorScheme.onSurfaceVariant,
)
