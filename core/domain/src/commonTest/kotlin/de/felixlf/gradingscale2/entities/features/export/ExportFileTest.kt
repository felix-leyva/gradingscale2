package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ExportFileTest {
    @Test
    fun printing_a_file_names_it_but_quotes_no_pupil() {
        val file = ExportFile(name = "grades.csv", mimeType = "text/csv", content = "Ana Pérez;1.3")

        assertEquals("ExportFile(name=grades.csv, mimeType=text/csv, content=13 characters)", file.toString())
    }

    @Test
    fun printing_a_folder_hides_the_path() {
        val result = ExportSaveResult(
            saved = persistentListOf(),
            place = SavedPlace.Folder("/home/ana.perez/grades.csv"),
            stop = null,
        )

        assertFalse("ana.perez" in result.toString())
    }
}
