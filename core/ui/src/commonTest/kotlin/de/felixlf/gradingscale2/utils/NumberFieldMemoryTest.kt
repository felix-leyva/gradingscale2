package de.felixlf.gradingscale2.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NumberFieldMemoryTest {
    private fun memory(number: Double? = 10.0) = NumberFieldMemory(initialText = "10", initialNumber = number)

    @Test
    fun `the first text is the app's until another one is seen`() {
        val memory = memory()

        memory.sees("10")
        assertFalse(memory.isTeachersText)
        assertFalse(memory.isUnattempted("10"))
        assertFalse(memory.isToAttemptOnLeaving("10"))

        memory.sees("1")
        assertTrue(memory.isTeachersText)
        memory.sees("10")
        assertTrue(memory.isTeachersText)
        assertTrue(memory.isUnattempted("10"))
        assertTrue(memory.isToAttemptOnLeaving("10"))
    }

    @Test
    fun `a sent text is attempted once and a refused one again on leaving`() {
        val memory = memory()
        memory.sees("5")
        assertTrue(memory.attempted("5", 5.0))
        assertFalse(memory.isUnattempted("5"))
        assertFalse(memory.isToAttemptOnLeaving("5"))
        assertTrue(memory.isUnattempted("56"))

        assertFalse(memory.attempted("5x", null))
        assertFalse(memory.isUnattempted("5x"))
        assertTrue(memory.isToAttemptOnLeaving("5x"))
    }

    @Test
    fun `writing makes the text the app's and forgets the attempts`() {
        val memory = memory()
        memory.sees("5")
        memory.attempted("5", null)

        memory.appWrote("6")
        memory.sees("6")
        assertFalse(memory.isTeachersText)
        assertFalse(memory.isToAttemptOnLeaving("6"))

        memory.sees("5")
        assertTrue(memory.isUnattempted("5"))
    }

    @Test
    fun `the last sent number is the answer and an earlier one is late`() {
        val memory = memory()
        memory.attempted("5", 5.0)
        memory.attempted("56", 56.0)
        memory.attempted("567", 67.0)

        assertEquals(NumberChange.LateAnswer, memory.numberIs(5.0))
        assertEquals(NumberChange.LateAnswer, memory.numberIs(56.0))
        assertEquals(NumberChange.Answer, memory.numberIs(67.0))
        assertEquals(NumberChange.None, memory.numberIs(67.0))
        assertEquals(NumberChange.Real, memory.numberIs(5.0))
    }

    @Test
    fun `a real change forgets everything that was sent`() {
        val memory = memory()
        memory.attempted("5", 5.0)
        memory.attempted("6", 6.0)

        assertEquals(NumberChange.Real, memory.numberIs(7.0))
        assertFalse(memory.attempted("7", 7.0), "nothing is waited for any more")
        assertEquals(NumberChange.Real, memory.numberIs(6.0))
        assertEquals(NumberChange.Real, memory.numberIs(5.0))
    }

    @Test
    fun `earlier numbers can be forgotten and the last one stays`() {
        val memory = memory()
        memory.attempted("5", 5.0)
        memory.attempted("6", 6.0)
        memory.forgetEarlierNumbers()
        assertEquals(NumberChange.Real, memory.numberIs(5.0))

        memory.attempted("8", 8.0)
        memory.forgetEarlierNumbers()
        assertEquals(NumberChange.Answer, memory.numberIs(8.0))
    }

    @Test
    fun `a number the state has already is not waited for`() {
        val memory = memory()
        assertFalse(memory.attempted("10.", 10.0))
        assertEquals(NumberChange.Real, memory.numberIs(11.0))
        assertEquals(NumberChange.Real, memory.numberIs(10.0))
    }

    @Test
    fun `while another number is on its way the present one is waited for too`() {
        val memory = memory()
        assertTrue(memory.attempted("5", 5.0))
        assertTrue(memory.attempted("10", 10.0))

        assertEquals(NumberChange.LateAnswer, memory.numberIs(5.0))
        assertEquals(NumberChange.Answer, memory.numberIs(10.0))
        assertFalse(memory.attempted("10.0", 10.0))
    }

    @Test
    fun `the last bits of a number do not matter and the smallest step does`() {
        val small = memory()
        small.attempted("1.905", 1.905)
        assertEquals(NumberChange.Answer, small.numberIs(1.9049999999999998))
        small.attempted("0", 0.0)
        assertEquals(NumberChange.Answer, small.numberIs(9e-10))
        small.attempted("0.5", 0.5)
        assertEquals(NumberChange.Real, small.numberIs(0.5 + 2e-9))

        val large = memory()
        large.attempted("25000000.75", 25_000_000.75)
        assertEquals(NumberChange.Answer, large.numberIs(25_000_000.76))
        large.attempted("25000000", 25_000_000.0)
        assertEquals(NumberChange.Real, large.numberIs(25_000_000.1))
    }

    @Test
    fun `from and to no number is a real change and nothing sent then is remembered`() {
        val memory = memory(number = null)
        assertFalse(memory.hasNumber)
        assertFalse(memory.attempted("5", 5.0))
        assertFalse(memory.isToAttemptOnLeaving("5"))

        assertEquals(NumberChange.None, memory.numberIs(null))
        assertEquals(NumberChange.Real, memory.numberIs(5.0))
        assertTrue(memory.hasNumber)
        assertEquals(NumberChange.Real, memory.numberIs(null))
    }
}
