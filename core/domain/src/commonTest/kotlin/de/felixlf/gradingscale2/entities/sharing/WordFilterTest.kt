package de.felixlf.gradingscale2.entities.sharing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WordFilterTest {
    @Test
    fun findsAWord_afterHarmlessOnes_inAnyCase_andGivesItAsTyped() {
        assertEquals("SHIT", WordFilter.firstBlocked("A good oral exam, SHIT happens"))
        assertEquals("Scheiße", WordFilter.firstBlocked("Note: (Scheiße)!"))
        assertEquals("mierda", WordFilter.firstBlocked("de-mierda"))
    }

    @Test
    fun aPartOfAWord_passes() {
        listOf("assessment", "Scunthorpe", "computación", "Fickert", "shitake").forEach {
            assertNull(WordFilter.firstBlocked(it), it)
        }
    }

    @Test
    fun wordsWithAnInnocentUse_pass() {
        val harmless = "summa cum laude, fag, slut, fart, negro, con, bite, Pute, Nazi, sex, penis, rape, Dick, " +
            "retard, polla, cono, cabro, Fick, zorra, verga, class, Bastard"

        assertNull(WordFilter.firstBlocked(harmless))
        // Whole phrases of other languages, and names of people.
        listOf(
            "Učenik je dva puta točno odgovorio",
            "puto, putas, putat",
            "Zich de tijd ten nutte maken",
            "Ms Joder, Mr Wichser, Prof. Fucks, Maricon",
        ).forEach { assertNull(WordFilter.firstBlocked(it), it) }
    }

    @Test
    fun accentsWrittenAsSeparateMarks_countAsTheLetterTheyMake() {
        assertEquals("coño", WordFilter.firstBlocked("con\u0303o"))
        assertEquals("cabrón", WordFilter.firstBlocked("cabro\u0301n"))
        assertNull(WordFilter.firstBlocked("la composicio\u0301n de la escen\u0303a"))
        assertNull(WordFilter.firstBlocked("fuck\u0302"))
    }

    @Test
    fun everyListEntry_isASingleLowerCaseWord() {
        BlockedWords.all.forEach {
            assertEquals(it, WordFilter.firstBlocked(it))
        }
    }

    @Test
    fun anEmptyText_passes() {
        assertNull(WordFilter.firstBlocked(""))
    }
}
