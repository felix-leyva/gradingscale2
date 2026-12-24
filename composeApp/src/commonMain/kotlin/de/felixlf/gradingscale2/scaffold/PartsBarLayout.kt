package de.felixlf.gradingscale2.scaffold

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** How the parts share the width of [PartsBar]; [itemWidths] in pixels. */
internal data class PartsBarLayout(
    val showsIcons: Boolean,
    val itemWidths: ImmutableList<Int>,
) {
    companion object {
        /**
         * With icons all items are equal when the longest one fits its share, as on most phones. Else every item gets
         * what its own word needs and the same part of the rest, so that the short words leave their room to the long
         * one. Icons only show where they take no room from a word.
         */
        fun of(
            wordWidths: ImmutableList<Int>,
            barWidth: Int,
            itemPadding: Int,
            iconWidth: Int,
            allowsIcons: Boolean,
        ): PartsBarLayout {
            val wordItems = wordWidths.map { it + itemPadding }
            val iconItems = wordItems.map { it + iconWidth }
            val showsIcons = allowsIcons && iconItems.sum() <= barWidth
            val neededWidths = if (showsIcons) iconItems else wordItems
            val equalWidth = barWidth / wordWidths.size
            val itemWidths = if (showsIcons && neededWidths.max() <= equalWidth) {
                neededWidths.map { equalWidth }
            } else {
                shareSpareWidth(neededWidths, barWidth)
            }
            return PartsBarLayout(showsIcons = showsIcons, itemWidths = itemWidths.toImmutableList())
        }

        private fun shareSpareWidth(neededWidths: List<Int>, barWidth: Int): List<Int> {
            val spareWidth = (barWidth - neededWidths.sum()).coerceAtLeast(0) / neededWidths.size
            return neededWidths.map { it + spareWidth }
        }
    }
}
