package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.Test
import kotlin.test.assertEquals

class SpreadsheetTextGuardTest {

    private fun guardIn(dialect: CsvDialect, text: String) = SpreadsheetTextGuard.guard(text, dialect)

    private fun assertGuarded(vararg texts: String) = CsvDialect.entries.forEach { assertGuardedIn(it, *texts) }

    private fun assertUnchanged(vararg texts: String) = CsvDialect.entries.forEach { assertUnchangedIn(it, *texts) }

    private fun assertGuardedIn(dialect: CsvDialect, vararg texts: String) =
        texts.forEach { assertEquals("'$it", guardIn(dialect, it), "$dialect <$it>") }

    private fun assertUnchangedIn(dialect: CsvDialect, vararg texts: String) =
        texts.forEach { assertEquals(it, guardIn(dialect, it), "$dialect <$it>") }

    @Test
    fun a_text_which_starts_like_a_formula_is_guarded() {
        assertGuarded("=1+1", "+49", "-x", "@SUM(A1)", "＝1", "＋1", "－1", "＠a")
        assertGuarded("  =1+1", "\u00A0=1+1")
        // Guarded twice: as a cell, and after the line break for a file opened with the other delimiter.
        assertEquals("'\n'=1+1", guardIn(CsvDialect.Comma, "\n=1+1"))
    }

    @Test
    fun a_leading_tab_or_carriage_return_is_guarded_whatever_follows() {
        assertGuarded("\tAnna", "\rAnna")
    }

    @Test
    fun ordinary_texts_stay() {
        assertUnchanged("", " ", "a=1", "Anna-Lena", "9b", "10", "0", "sehr gut", "1. Klausur", "1-2 Seiten")
        assertUnchanged("A-", "B+", "e5", "1e", "x1-2", "1.2 a", "100 % richtig", "Note 1.3", "1 1/2 Punkte")
        assertUnchanged("1. Maiausflug", "1. Mai Feier", "2 Marienplatz", "1. Decke", "Mai", "123 Mai")
    }

    @Test
    fun the_decimals_of_the_dialect_stay() {
        assertUnchangedIn(CsvDialect.Semicolon, "1,3", "1,000", " 10,25 ")
        assertUnchangedIn(CsvDialect.Comma, "1.3", "1.000", " 10.25 ")
    }

    @Test
    fun digits_with_the_other_separator_are_guarded() {
        assertGuardedIn(CsvDialect.Semicolon, "1.3", "8.1", "10.2", " 1.3 ", ".5", "1.000,5")
        assertGuardedIn(CsvDialect.Comma, "1,3", "1,0", "1,000", " 1,3 ", ",5", "1,000.5", "1,000,000")
    }

    @Test
    fun a_fraction_or_percent_is_guarded() {
        assertGuarded("1 1/2", "12\u00A03/4", "50%", "50 %", "12,5%", "12.5 %", ".5%")
    }

    @Test
    fun a_day_with_a_month_name_is_guarded() {
        assertGuarded("1. Mai", "12. März", "1-Jan", "1 jan", "3.Okt.", "24. DEZEMBER 2026", "5/May/26", "1. MÄRZ")
    }

    @Test
    fun a_number_with_a_trailing_sign_is_guarded() {
        assertGuarded("2+", "3-", "1,5+", "2.3-", " 2+ ")
    }

    @Test
    fun a_date_or_time_shape_is_guarded() {
        assertGuarded("1-2", "2026-01-31", "9/1", "1/2/2026", "1.2.", "1.2.2026", "8:30", "12:30:00", " 1-2 ")
    }

    @Test
    fun an_exponent_form_is_guarded() {
        assertGuarded("1E5", "1e5", "2E+10", "1,5e-3", "1.e3", ".5E2")
    }

    @Test
    fun a_trigger_after_a_delimiter_inside_the_text_is_guarded_there() {
        listOf(",", ";", "\t", "\r", "\n").forEach { delimiter ->
            assertEquals("a$delimiter'=1", guardIn(CsvDialect.Comma, "a$delimiter=1"))
            assertEquals("a$delimiter  '@x", guardIn(CsvDialect.Comma, "a$delimiter  @x"))
        }
        assertEquals("a,'+1;'-2,'＝3", guardIn(CsvDialect.Comma, "a,+1;-2,＝3"))
        assertEquals("'=a;'=b", guardIn(CsvDialect.Comma, "=a;=b"))
        assertUnchanged("a, b = c", "Meier, Anna-Lena")
    }

    /** A spreadsheet drops the quotes at the start of such a cell, so the trigger behind them would run. */
    @Test
    fun quotes_between_the_delimiter_and_the_trigger_do_not_hide_it() {
        assertEquals("a,\"'=1", guardIn(CsvDialect.Comma, "a,\"=1"))
        assertEquals("a; \"\" '=1", guardIn(CsvDialect.Comma, "a; \"\" =1"))
    }
}
