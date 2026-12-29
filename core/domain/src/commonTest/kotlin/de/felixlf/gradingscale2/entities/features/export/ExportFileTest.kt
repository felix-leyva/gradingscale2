package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.Test
import kotlin.test.assertEquals

class ExportFileTest {
    @Test
    fun printing_a_file_names_it_but_quotes_no_pupil() {
        val file = ExportFile(name = "grades.csv", mimeType = "text/csv", content = "Ana Pérez;1.3")

        assertEquals("ExportFile(name=grades.csv, mimeType=text/csv, content=13 characters)", file.toString())
    }
}
