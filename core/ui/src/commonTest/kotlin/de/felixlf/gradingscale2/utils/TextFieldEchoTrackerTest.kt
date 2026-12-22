package de.felixlf.gradingscale2.utils

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextFieldEchoTrackerTest {
    private val sut = TextFieldEchoTracker(initialText = "")

    private fun type(vararg texts: String) = texts.forEach { assertTrue(sut.recordEdit(it), it) }

    @Test
    fun `the first text is not an edit`() {
        assertFalse(TextFieldEchoTracker(initialText = "9b").recordEdit("9b"))
    }

    @Test
    fun `a late answer to an older edit is an echo`() {
        type("P", "Pa", "Pau")

        assertFalse(sut.receive("P"))
        type("Paul")
        assertFalse(sut.receive("Pa"))
        assertFalse(sut.receive("Pau"))
        assertFalse(sut.receive("Paul"))
    }

    @Test
    fun `answers that were skipped do not turn the newest answer into a change`() {
        type("P", "Pa", "Pau", "Paul")

        assertFalse(sut.receive("Pa"))
        assertFalse(sut.receive("Paul"))
    }

    @Test
    fun `clearing the field after an add is an external change`() {
        type("P", "Pa")
        assertFalse(sut.receive("Pa"))

        assertTrue(sut.receive(""))
        assertFalse(sut.recordEdit(""), "the cleared text is not sent back")
    }

    @Test
    fun `clearing wins even while the last edit is still unanswered`() {
        type("P", "Pa")
        assertFalse(sut.receive("P"))

        assertTrue(sut.receive(""))
    }

    @Test
    fun `an answered edit can be set from outside again`() {
        type("9", "9c")
        assertFalse(sut.receive("9"))
        assertFalse(sut.receive("9c"))

        assertTrue(sut.receive("9"), "a revert to a text typed earlier")
    }

    @Test
    fun `typing after an external change is an edit again`() {
        assertTrue(sut.receive("50"))

        type("5")
        assertFalse(sut.receive("5"))
    }

    @Test
    fun `texts the UIState cannot tell apart answer each other`() {
        val sut = TextFieldEchoTracker(initialText = "5") { (it.toIntOrNull() ?: 0).toString() }

        assertTrue(sut.recordEdit(""))
        assertFalse(sut.receive("0"), "a cleared number field must not snap to 0")
        assertTrue(sut.receive("7"))
    }
}
