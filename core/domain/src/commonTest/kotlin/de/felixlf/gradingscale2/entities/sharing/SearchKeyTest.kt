package de.felixlf.gradingscale2.entities.sharing

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchKeyTest {
    @Test
    fun case_accents_and_outer_blanks_do_not_count() {
        assertEquals("munchen", SearchKey.of("  München "))
        assertEquals("lodz straße".replace("ß", "ss"), SearchKey.of("Łódź Straße"))
        assertEquals("zilina cesky", SearchKey.of("Žilina Český"))
    }

    @Test
    fun an_accent_written_as_a_separate_mark_is_dropped_too() {
        assertEquals("munchen", SearchKey.of("Mu\u0308nchen"))
        assertEquals("ab", SearchKey.of("a\u0300b\u036F"))
    }

    @Test
    fun a_key_is_cut_to_the_server_limit_after_folding_and_keeps_pairs_whole() {
        assertEquals("s".repeat(120), SearchKey.of("ß".repeat(100)))
        assertEquals("a".repeat(119), SearchKey.of("a".repeat(119) + "😀"))
        assertEquals("a".repeat(118) + "😀", SearchKey.of("a".repeat(118) + "😀b"))
    }
}
