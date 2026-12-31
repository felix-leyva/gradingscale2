package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AcceptedNumbersTest {
    @Test
    fun `a percentage stays between 0 and 100`() {
        val cases = mapOf("-0.01" to 0.0, "0" to 0.0, "0,5" to 0.5, "99.99" to 99.99, "100" to 100.0, "100.01" to 100.0)

        cases.forEach { (text, number) -> assertEquals(number, acceptedPercent(text), text) }
    }

    @Test
    fun `an amount is at least a hundredth and has no upper limit`() {
        val cases = mapOf("-5" to 0.01, "0." to 0.01, "0.009" to 0.01, "0.01" to 0.01, "0,011" to 0.011, "1000000" to 1_000_000.0)

        cases.forEach { (text, number) -> assertEquals(number, acceptedAmount(text), text) }
    }

    @Test
    fun `what is no number is not accepted`() {
        listOf("", " ", ".", "abc", "NaN", "1e400").forEach { text ->
            assertNull(acceptedPercent(text), text)
            assertNull(acceptedAmount(text), text)
        }
    }
}
