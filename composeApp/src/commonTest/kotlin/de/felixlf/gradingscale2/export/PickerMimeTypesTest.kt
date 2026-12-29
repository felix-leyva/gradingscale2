package de.felixlf.gradingscale2.export

import kotlin.test.Test
import kotlin.test.assertEquals

class PickerMimeTypesTest {
    private val workbook = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private val device = mapOf("json" to "application/json", "xlsx" to "application/vnd.ms-excel")

    private fun typesFor(fileName: String, requested: String) = pickerMimeTypes(fileName, requested, device::get)

    @Test
    fun `the type of the device comes first and the requested one stays`() {
        assertEquals(listOf("application/vnd.ms-excel", workbook), typesFor("grades.xlsx", workbook))
    }

    @Test
    fun `only the last extension counts, whatever its case`() {
        assertEquals(listOf("application/vnd.ms-excel", workbook), typesFor("all.json.XLSX", workbook))
    }

    @Test
    fun `a type both agree on is asked for once`() {
        assertEquals(listOf("application/json"), typesFor("all.json", "application/json"))
    }

    @Test
    fun `an extension the device does not know keeps the requested type`() {
        assertEquals(listOf("text/plain"), typesFor("notes.txt", "text/plain"))
    }

    @Test
    fun `a name without an extension keeps the requested type`() {
        assertEquals(listOf(workbook), typesFor("xlsx", workbook))
    }
}
