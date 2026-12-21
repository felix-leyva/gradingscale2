package de.felixlf.gradingscale2.entities.features.classes.common

import kotlin.test.Test
import kotlin.test.assertEquals

class StudentInitialsTest {
    @Test
    fun initials_firstAndLastWord() {
        assertEquals("AB", StudentInitials.of("Anna Becker"))
        assertEquals("AB", StudentInitials.of("  anna   becker "))
        assertEquals("AB", StudentInitials.of("Anna-Lena Maria Becker"))
        assertEquals("TK", StudentInitials.of("tim krüger"))
        assertEquals("ÖÇ", StudentInitials.of("Ömer Çelik"))
    }

    @Test
    fun initials_singleWord_oneLetter() {
        assertEquals("A", StudentInitials.of("Anna"))
    }

    @Test
    fun initials_blank_questionMark() {
        assertEquals("?", StudentInitials.of(""))
        assertEquals("?", StudentInitials.of("   "))
    }

    @Test
    fun initials_surrogatePair_keptWhole() {
        assertEquals("\uD83D\uDE00B", StudentInitials.of("\uD83D\uDE00 Becker"))
    }
}
