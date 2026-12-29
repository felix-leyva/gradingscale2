package de.felixlf.gradingscale2.entities.features.export.xlsx

import kotlin.test.Test
import kotlin.test.assertEquals

class SheetNameTest {
    @Test
    fun each_forbidden_character_is_replaced() {
        ":\\/?*[]\u0000\n\t\u007F".forEach { assertEquals("a-b", SheetName.of("a${it}b"), "code ${it.code}") }
    }

    @Test
    fun an_allowed_name_stays() {
        assertEquals("9b Noten – Übung's (2)", SheetName.of("9b Noten – Übung's (2)"))
        assertEquals("History 9b", SheetName.of("History 9b"))
    }

    @Test
    fun at_most_31_units_without_halving_a_pair() {
        assertEquals("a".repeat(31), SheetName.of("a".repeat(31)))
        assertEquals("a".repeat(31), SheetName.of("a".repeat(32)))
        assertEquals("a".repeat(30), SheetName.of("a".repeat(30) + "\uD83D\uDE00"))
        assertEquals("a".repeat(29) + "\uD83D\uDE00", SheetName.of("a".repeat(29) + "\uD83D\uDE00"))
    }

    @Test
    fun no_apostrophe_or_space_at_either_end_also_after_the_cut() {
        assertEquals("a", SheetName.of("'a'"))
        assertEquals("a", SheetName.of(" ' a ' "))
        assertEquals("a".repeat(30), SheetName.of("a".repeat(30) + "'b"))
    }

    @Test
    fun nothing_left_gives_a_default() {
        listOf("", "   ", "'", "' '").forEach { assertEquals("Sheet1", SheetName.of(it), it) }
    }

    @Test
    fun the_name_excel_keeps_for_itself_gets_an_underscore() {
        listOf("History", "history", "HISTORY", "'History'").forEach {
            assertEquals(it.trim('\'') + "_", SheetName.of(it))
        }
    }
}
