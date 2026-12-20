package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StudentNameParserTest {

    @Test
    fun parse_splitsLinesTrimsDropsBlankKeepsDuplicates() {
        val pasted = "\n  \r\n  Anna Becker  \r\nBecker, Anna\rJonas Weber\n\nAnna Becker\n\t\n"
        assertEquals(listOf("Anna Becker", "Becker, Anna", "Jonas Weber", "Anna Becker"), StudentNameParser.parse(pasted))
    }

    @Test
    fun parse_singleNameWithoutNewline() {
        assertEquals(listOf("Paul Schneider"), StudentNameParser.parse(" Paul Schneider "))
    }

    @Test
    fun parse_blankInput_isEmpty() {
        assertTrue(StudentNameParser.parse("").isEmpty())
        assertTrue(StudentNameParser.parse("\n \n").isEmpty())
        assertTrue(StudentNameParser.parse("\r\n\t\r").isEmpty())
    }
}
