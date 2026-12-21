package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchoolClassNamesTest {

    @Test
    fun matches_trimmed_case_insensitive_and_never_blank() {
        assertTrue(SchoolClassNames.matches("9b", " 9B "))
        assertTrue(SchoolClassNames.matches(" 9B ", "9b"))
        assertTrue(SchoolClassNames.matches("9b", "9b"))
        assertFalse(SchoolClassNames.matches("9b", "9c"))
        assertFalse(SchoolClassNames.matches("9b", ""))
        assertFalse(SchoolClassNames.matches("", "9b"))
        assertFalse(SchoolClassNames.matches("", ""))
        assertFalse(SchoolClassNames.matches("  ", ""))
        assertFalse(SchoolClassNames.matches("  ", "  "))
    }

    @Test
    fun matches_uses_unicode_rules_unlike_sqlite() {
        // OQ-6 A: Kotlin folds Unicode case and trims every whitespace; SQLite's LOWER/TRIM would keep these apart.
        assertTrue(SchoolClassNames.matches("Übung", "übung"))
        assertTrue(SchoolClassNames.matches("\t9b", "9b"))
        assertFalse(SchoolClassNames.matches("\t", ""))
    }
}
