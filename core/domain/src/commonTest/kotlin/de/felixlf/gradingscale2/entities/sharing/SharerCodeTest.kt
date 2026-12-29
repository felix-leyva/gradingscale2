package de.felixlf.gradingscale2.entities.sharing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharerCodeTest {
    @Test
    fun a_random_code_has_22_url_safe_characters() {
        val codes = List(50) { SharerCode.random() }

        codes.forEach { assertTrue(it.value.matches(Regex("[A-Za-z0-9_-]{22}")), it.value) }
        assertNotEquals(codes.first(), codes.last())
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun only_codes_of_that_form_are_read() {
        assertNotNull(SharerCode.parseOrNull("Aa0_-".repeat(4) + "Aa"))
        assertNull(SharerCode.parseOrNull("A".repeat(21)))
        assertNull(SharerCode.parseOrNull("A".repeat(23)))
        assertNull(SharerCode.parseOrNull("A".repeat(21) + "/"))
        assertNull(SharerCode.parseOrNull("A".repeat(21) + "+"))
    }
}
