package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import kotlin.test.Test
import kotlin.test.assertEquals

class CsvDialectForTest {
    @Test
    fun onlyADecimalComma_needsSemicolonsBetweenTheColumns() {
        assertEquals(CsvDialect.Semicolon, csvDialectFor(','))
        assertEquals(CsvDialect.Comma, csvDialectFor('.'))
        // The Arabic decimal sign.
        assertEquals(CsvDialect.Comma, csvDialectFor('\u066B'))
    }
}
