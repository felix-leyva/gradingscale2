package de.felixlf.gradingscale2.entities.sharing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareIdTest {
    @Test
    fun a_random_id_is_a_code_of_22_url_safe_characters() {
        val ids = List(50) { ShareId.random() }

        ids.forEach { assertTrue(it.value.matches(Regex("[A-Za-z0-9_-]{22}")), it.value) }
        assertNotEquals(ids.first(), ids.last())
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun only_codes_of_that_form_are_read() {
        assertNotNull(ShareId.parseOrNull("Aa0_-".repeat(4) + "Aa"))
        assertNull(ShareId.parseOrNull("A".repeat(21)))
        assertNull(ShareId.parseOrNull("A".repeat(23)))
        assertNull(ShareId.parseOrNull("A".repeat(21) + "/"))
        assertNull(ShareId.parseOrNull("A".repeat(21) + "+"))
    }
}
