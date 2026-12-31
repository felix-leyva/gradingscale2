package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [cells] = how many cells, header and body, must have a padding. See `CELL_STYLE` for why the limit matters. */
internal fun assertPaddingLeavesRoomForTheWords(html: String, cells: Int) {
    val cellPadding = Regex("cellpadding=\"(\\d+)\"").findAll(html).single().groupValues[1].toInt()
    val paddings = Regex("padding: *([^;\"]+)").findAll(html).map { it.groupValues[1].trim() }.toList()

    assertEquals(cells, paddings.size, html)
    paddings.forEach { padding -> assertTrue(horizontalPixels(padding).all { it <= cellPadding }, padding) }
}

/** CSS order: top, right, bottom, left; a missing left is the right, a missing right the top. */
private fun horizontalPixels(padding: String): List<Int> {
    val sides = padding.split(Regex(" +")).map { it.removeSuffix("px").toInt() }
    val right = sides.getOrElse(1) { sides.first() }
    return listOf(right, sides.getOrElse(3) { right })
}
