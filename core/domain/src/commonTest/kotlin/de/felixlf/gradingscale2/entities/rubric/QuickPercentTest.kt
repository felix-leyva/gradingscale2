package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuickPercentTest {
    @Test
    fun `all that reads 100 percent is full`() {
        assertEquals(QuickPercent.Full, QuickPercent.of(1.0))
        assertEquals(QuickPercent.Full, QuickPercent.of(1.0 - 1e-10))
        assertNull(QuickPercent.of(0.9999))
        assertNull(QuickPercent.of(1.0 - 1e-8))
    }

    @Test
    fun `only exactly nothing is zero`() {
        assertEquals(QuickPercent.Zero, QuickPercent.of(0.0))
        assertEquals(QuickPercent.Zero, QuickPercent.of(-0.0))
        assertNull(QuickPercent.of(1e-10))
        assertNull(QuickPercent.of(0.0001))
    }

    @Test
    fun `anything else is neither`() = listOf(0.5, -0.1, 1.2, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
        .forEach { assertNull(QuickPercent.of(it), "$it") }

    @Test
    fun `each value is found by its own fraction`() =
        QuickPercent.entries.forEach { assertEquals(it, QuickPercent.of(it.fraction)) }
}
