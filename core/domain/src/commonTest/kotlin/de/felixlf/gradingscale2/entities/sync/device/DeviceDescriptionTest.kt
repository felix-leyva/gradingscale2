package de.felixlf.gradingscale2.entities.sync.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DeviceDescriptionTest {
    private fun nameOf(name: String?) = DeviceDescription(name, DeviceKind.Phone).name

    @Test
    fun aNameIsTrimmedAndABlankOneIsNone() {
        assertEquals("Pixel 8", nameOf("  Pixel 8\n"))
        assertNull(nameOf(" \t "))
        assertNull(nameOf(""))
        assertNull(nameOf(null))
    }

    @Test
    fun aNameHasAtMost100Characters() {
        assertEquals("n".repeat(99), nameOf("n".repeat(99)))
        assertEquals("n".repeat(100), nameOf("n".repeat(100)))
        assertEquals("n".repeat(100), nameOf("n".repeat(101)))
        assertEquals("n".repeat(100), nameOf(" " + "n".repeat(100)), "spaces around it do not count")
        assertEquals("n".repeat(99), nameOf("n".repeat(99) + " n"), "no space is left at the cut")
    }

    @Test
    fun aCharacterOfTwoUnitsIsKeptWholeOrLeftOut() {
        val phone = "\uD83D\uDCF1"

        assertEquals("n".repeat(98) + phone, nameOf("n".repeat(98) + phone + "n"))
        assertEquals("n".repeat(99), nameOf("n".repeat(99) + phone))
        assertEquals("n".repeat(98), nameOf("n".repeat(98) + " " + phone))
    }

    @Test
    fun theNameIsNotPrinted() {
        assertFalse("Felix" in DeviceDescription("Felix's phone", DeviceKind.Phone).toString())
    }
}
