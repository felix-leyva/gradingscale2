package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect

/**
 * The [items] of a rail as one group of tabs. It scrolls when the window is too low, and everything that [itemContent]
 * shows for the [selected] item is scrolled into view.
 */
@Composable
internal fun <T : Any> ScrollingRailColumn(
    items: List<T>,
    selected: T?,
    spacing: Dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val scrollState = rememberScrollState()
    val itemBounds = remember { mutableStateMapOf<T, IntRect>() }
    val selectedBounds = selected?.let(itemBounds::get)
    LaunchedEffect(selectedBounds, scrollState.viewportSize) {
        if (selectedBounds == null || scrollState.viewportSize == 0) return@LaunchedEffect
        // Without animation: animations started by a window resize freeze the desktop app.
        scrollState.scrollTo(
            scrollToShow(
                itemTop = selectedBounds.top,
                itemBottom = selectedBounds.bottom,
                viewportHeight = scrollState.viewportSize,
                current = scrollState.value,
            ),
        )
    }
    Column(
        modifier = modifier.fillMaxHeight().verticalScroll(scrollState).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        items.forEach { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Not boundsInParent: those are empty for an item that is scrolled out.
                    .onPlaced { itemBounds[item] = it.size.toIntRect().translate(it.positionInParent().round()) },
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                itemContent(item)
            }
        }
    }
}

/** The smallest scroll that shows the whole item; an item higher than the viewport starts at its top. */
internal fun scrollToShow(itemTop: Int, itemBottom: Int, viewportHeight: Int, current: Int): Int = when {
    itemBottom - itemTop >= viewportHeight || itemTop < current -> itemTop
    itemBottom > current + viewportHeight -> itemBottom - viewportHeight
    else -> current
}
