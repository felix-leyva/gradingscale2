package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput.Empty
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput.Invalid
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput.Valid
import kotlin.test.Test
import kotlin.test.assertEquals

class ExactPercentParserTest {
    private fun parse(text: String) = ExactPercentParser.parse(text)

    @Test
    fun parse_commaAndDot_giveTheSameFraction() {
        assertEquals(Valid(0.725), parse("72,5"))
        assertEquals(Valid(0.725), parse("72.5"))
        assertEquals(Valid(0.7225), parse("72,25"))
    }

    @Test
    fun parse_keepsTheExactDivisionResult() {
        // The values the prefill must reproduce: IEEE-754 results of percent / 100, not rounded.
        assertEquals(Valid(0.9198999999999999), parse("91.99"))
        assertEquals(Valid(0.7212000000000001), parse("72.12"))
        assertEquals(Valid(0.88), parse("88"))
        assertEquals(Valid(0.92), parse("92"))
        assertEquals(Valid(0.81), parse("81"))
    }

    @Test
    fun parse_boundaries() {
        assertEquals(Valid(0.0), parse("0"))
        assertEquals(Valid(1.0), parse("100"))
        assertEquals(Valid(1.0), parse("100.0"))
        assertEquals(Valid(1.0), parse("100,00"))
        assertEquals(Valid(0.9998999999999999), parse("99.99"))
        assertEquals(Invalid, parse("100.01"))
        assertEquals(Invalid, parse("100.5"))
        assertEquals(Invalid, parse("101"))
        assertEquals(Invalid, parse("999"))
        assertEquals(Invalid, parse("1000"))
    }

    @Test
    fun parse_leadingZerosAndBlanks() {
        assertEquals(Valid(0.07), parse("007"))
        assertEquals(Valid(0.87), parse(" 87 "))
        assertEquals(Valid(0.05), parse("\t5\n"))
    }

    @Test
    fun parse_moreThanTwoDecimals_isInvalid() {
        assertEquals(Invalid, parse("72.125"))
        assertEquals(Invalid, parse("80.999"))
        assertEquals(Invalid, parse("0,001"))
    }

    @Test
    fun parse_numbersALocaleFreeToDoubleWouldAccept_areInvalid() {
        listOf("1e2", "-1", "+5", ".5", "72,", "72.", "1,2,3", "1.2.3", "NaN", "Infinity", "abc", "7 2", "72%", "0x10")
            .forEach { text -> assertEquals(Invalid, parse(text), text) }
    }

    @Test
    fun parse_blank_isEmpty() {
        assertEquals(Empty, parse(""))
        assertEquals(Empty, parse("   "))
    }

    @Test
    fun parse_valid_exposesTheFraction() {
        assertEquals(0.725, (parse("72,5") as Valid).fraction)
    }
}
