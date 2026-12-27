package de.felixlf.gradingscale2.export

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TemporaryExportsTest {
    private val folder = mutableListOf("of an ended process")
    private val sut = TemporaryExports(deleteAll = folder::clear)

    @Test
    fun theFirstCall_deletesWhatAnEndedProcessLeft_andNoLaterOneDeletesAnything() = runTest {
        sut.deleteLeftoversOfEarlierProcess()
        assertEquals(emptyList(), folder)
        folder += "of this process"

        // The screens appear again.
        sut.deleteLeftoversOfEarlierProcess()

        assertEquals(listOf("of this process"), folder)
    }

    @Test
    fun anExportBeforeTheFirstCall_isNotDeletedByIt() = runTest {
        sut.replaceAll { folder += "new" }

        sut.deleteLeftoversOfEarlierProcess()

        assertEquals(listOf("new"), folder)
    }

    @Test
    fun everyExport_replacesTheOneBefore() = runTest {
        val written = sut.replaceAll { folder.add("first") }
        sut.replaceAll { folder += "second" }

        assertEquals(true, written)
        assertEquals(listOf("second"), folder)
    }
}
