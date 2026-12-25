package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom.FieldOnly
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom.Full
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom.Short
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyboardRoomTest {
    private fun KeyboardRoom.after(keyboard: Dp, height: Dp = 360.dp, statusBar: Dp = 28.dp, fontScale: Float = 1f) =
        next(windowHeight = height, topInset = statusBar, keyboard = keyboard, fontScale = fontScale)

    @Test
    fun `A window of 480 dp shows everything whatever the keyboard does`() {
        KeyboardRoom.entries.forEach { before ->
            listOf(0.dp, 65.dp, 300.dp, 480.dp).forEach { assertEquals(Full, before.after(it, height = 480.dp), "$before, $it") }
        }
        assertEquals(FieldOnly, Full.after(400.dp, height = 479.dp))
        assertEquals(Short, Full.after(65.dp, height = 479.dp))
    }

    @Test
    fun `The suggestion strip of a hardware keyboard is no keyboard`() {
        assertEquals(Full, Full.after(0.dp))
        assertEquals(Full, Full.after(64.dp))
        assertEquals(Short, Full.after(65.dp))
    }

    /** 360 − 28 − 48 leaves 284 dp for keyboard and field; the field needs 88 dp, at 200 % 128 dp. */
    @Test
    fun `The title goes where it would take the place of the field and its label`() {
        assertEquals(Short, Full.after(196.dp))
        assertEquals(FieldOnly, Full.after(197.dp))
        assertEquals(Short, Full.after(156.dp, fontScale = 2f))
        assertEquals(FieldOnly, Full.after(157.dp, fontScale = 2f))
    }

    @Test
    fun `A status bar counts with at least the 24 dp that a sheet keeps`() {
        listOf(0.dp, 24.dp).forEach { statusBar ->
            assertEquals(Short, Full.after(200.dp, statusBar = statusBar), "$statusBar")
            assertEquals(FieldOnly, Full.after(201.dp, statusBar = statusBar), "$statusBar")
        }
        assertEquals(FieldOnly, Full.after(200.dp, statusBar = 25.dp))
    }

    /** Heights measured on an emulator with its suggestion strip, and two lower ones. */
    @Test
    fun `The keyboards of real phones`() {
        data class Phone(val height: Dp, val keyboard: Dp, val normal: KeyboardRoom, val doubled: KeyboardRoom)
        listOf(
            Phone(360.dp, 235.dp, normal = FieldOnly, doubled = FieldOnly),
            Phone(360.dp, 200.dp, normal = FieldOnly, doubled = FieldOnly),
            Phone(360.dp, 170.dp, normal = Short, doubled = FieldOnly),
            Phone(411.dp, 261.dp, normal = FieldOnly, doubled = FieldOnly),
            Phone(411.dp, 230.dp, normal = Short, doubled = FieldOnly),
        ).forEach { phone ->
            assertEquals(phone.normal, Full.after(phone.keyboard, phone.height), "$phone")
            assertEquals(phone.doubled, Full.after(phone.keyboard, phone.height, fontScale = 2f), "$phone")
        }
    }

    @Test
    fun `The title does not come back while the keyboard is only getting lower`() {
        listOf(235.dp, 190.dp, 65.dp).forEach { assertEquals(FieldOnly, FieldOnly.after(it), "$it") }
        assertEquals(Full, FieldOnly.after(64.dp))
        assertEquals(Full, FieldOnly.after(235.dp, height = 480.dp))
        assertEquals(FieldOnly, Short.after(235.dp))
        assertEquals(Short, Short.after(170.dp))
    }

    /** Compose may compute a derived state again without a change. */
    @Test
    fun `The same values again change nothing`() = KeyboardRoom.entries.forEach { before ->
        listOf(0.dp, 64.dp, 65.dp, 170.dp, 196.dp, 197.dp, 235.dp).forEach { keyboard ->
            val room = before.after(keyboard)
            assertEquals(room, room.after(keyboard), "$before, $keyboard")
        }
    }
}
