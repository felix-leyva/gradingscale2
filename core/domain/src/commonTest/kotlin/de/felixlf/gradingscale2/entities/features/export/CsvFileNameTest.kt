package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.Test
import kotlin.test.assertEquals

class CsvFileNameTest {
    private fun nameOf(vararg parts: String) = csvFileName(*parts, fallback = "Grades")

    @Test
    fun the_parts_are_joined_with_a_space() {
        assertEquals("Vortrag 9b.csv", nameOf("Vortrag", "9b"))
        assertEquals("Prüfung Übung ß.csv", nameOf("Prüfung", "Übung ß"))
    }

    @Test
    fun each_character_a_file_system_refuses_is_replaced() {
        "<>:\"/\\|?*\u0000\u001B\u007F".forEach { character ->
            assertEquals("a-b.csv", nameOf("a${character}b"), "code ${character.code}")
        }
    }

    @Test
    fun a_line_break_or_tab_becomes_a_space() {
        assertEquals("a b c.csv", nameOf("a\nb\tc"))
    }

    @Test
    fun a_blank_part_leaves_no_gap() {
        assertEquals("9b.csv", nameOf("  ", "9b"))
        assertEquals("Test.csv", nameOf("Test", ""))
    }

    @Test
    fun without_any_usable_part_the_fallback_is_the_name() {
        listOf(arrayOf(), arrayOf(""), arrayOf(" ", "\n"), arrayOf("..."), arrayOf(". .")).forEach { parts ->
            assertEquals("Grades.csv", nameOf(*parts), parts.joinToString("|"))
        }
    }

    @Test
    fun dots_stay_inside_and_go_from_the_ends() {
        assertEquals("1. Test 2.5.csv", nameOf(".1. Test", "2.5."))
    }

    @Test
    fun a_path_cannot_leave_its_folder() {
        assertEquals("-..-secret.csv", nameOf("../../secret"))
    }

    @Test
    fun a_long_name_is_cut_after_80_characters() {
        assertEquals("a".repeat(80) + ".csv", nameOf("a".repeat(80)))
        assertEquals("a".repeat(80) + ".csv", nameOf("a".repeat(81), "9b"))
        assertEquals("a".repeat(79) + ".csv", nameOf("a".repeat(79), "9b"))
    }

    @Test
    fun a_cut_never_halves_a_character() {
        assertEquals("a".repeat(79) + ".csv", nameOf("a".repeat(79) + "\uD83D\uDE00"))
        assertEquals("a".repeat(78) + "\uD83D\uDE00.csv", nameOf("a".repeat(78) + "\uD83D\uDE00"))
    }
}
