package de.felixlf.gradingscale2.scaffold

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * The colours of the three parts in bar and rail. The caller decides between the neutral ones ([neutralPartsColors],
 * [neutralRailPartsColors]) and [editingPartsColors].
 */
@Immutable
internal data class PartsNavigationColors(
    val container: Color,
    val items: CompactNavigationBarColors,
)

/** For [PartsBar] and [PhoneSideRails]. */
@Composable
internal fun neutralPartsColors(): PartsNavigationColors =
    PartsNavigationColors(container = MaterialTheme.colorScheme.surfaceContainer, items = compactNavigationBarColors())

/** For [RailPartsGroup]: the group must stand out from the rail around it. */
@Composable
internal fun neutralRailPartsColors(): PartsNavigationColors =
    PartsNavigationColors(container = MaterialTheme.colorScheme.surfaceContainerHighest, items = compactNavigationBarColors())

/** The same accent as the title of the rubric or class that is being edited. */
@Composable
internal fun editingPartsColors(): PartsNavigationColors {
    val editing = MaterialTheme.rubricColors.editing
    return PartsNavigationColors(
        container = editing.container,
        items = CompactNavigationBarColors(
            selected = editing.onSelected,
            indicator = editing.selected,
            unselected = editing.onContainer,
            selectedLabel = editing.onContainer,
        ),
    )
}
