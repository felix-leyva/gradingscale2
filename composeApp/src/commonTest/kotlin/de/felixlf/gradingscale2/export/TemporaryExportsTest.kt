package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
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
    fun copiesWhichNobodyTook_goAtOnce() = runTest {
        listOf(ExportSaveStop.Cancelled, ExportSaveStop.Failed, ExportSaveStop.NoSpace, ExportSaveStop.NoPermission).forEach { stop ->
            sut.replaceAll { folder += "new" }

            sut.deleteUnlessTaken(stop)

            assertEquals(emptyList(), folder, "$stop")
        }
    }

    @Test
    fun copiesWhichWereTaken_stay() = runTest {
        sut.replaceAll { folder += "new" }

        sut.deleteUnlessTaken(stop = null)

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
