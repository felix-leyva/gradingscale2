package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PickThenWriteTest {
    private val steps = mutableListOf<String>()
    private var answer: Either<ExportSaveStop, String> = "place".right()
    private var written: Either<SaveFailure, Unit> = Unit.right()
    private var dialogGate = CompletableDeferred(Unit)
    private var writeGate = CompletableDeferred(Unit)

    private suspend fun save(): ExportSaveResult = pickThenWrite(
        pick = {
            steps += "pick"
            dialogGate.await()
            answer
        },
        write = { target ->
            steps += "write $target"
            writeGate.await()
            steps += "written $target"
            written
        },
    )

    @Test
    fun theFileIsWrittenToTheChosenPlace() = runTest {
        assertEquals(ExportSaveResult.Saved(SavedPlace.Chosen), save())
        assertEquals(listOf("pick", "write place", "written place"), steps)
    }

    @Test
    fun aCancelledDialog_writesNothing() = runTest {
        answer = ExportSaveStop.Cancelled.left()

        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.Cancelled), save())
        assertEquals(listOf("pick"), steps)
    }

    @Test
    fun aFailedWrite_saysWhyAndWhetherAnOlderFileSuffered() = runTest {
        written = SaveFailure(ExportSaveStop.NoSpace, isOlderFileIncomplete = true).left()
        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.NoSpace, isOlderFileIncomplete = true), save())

        written = SaveFailure(ExportSaveStop.NoPermission).left()
        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.NoPermission), save())
    }

    @Test
    fun aWindowClosedDuringTheDialog_writesNothing() = runTest {
        dialogGate = CompletableDeferred()
        val export = launch { save() }
        runCurrent()

        export.cancelAndJoin()
        dialogGate.complete(Unit)
        runCurrent()

        assertEquals(listOf("pick"), steps)
    }

    @Test
    fun aWindowClosedDuringTheWrite_letsItFinish() = runTest {
        writeGate = CompletableDeferred()
        val export = launch { save() }
        runCurrent()

        export.cancel()
        runCurrent()
        assertEquals(listOf("pick", "write place"), steps)
        writeGate.complete(Unit)
        export.join()

        assertEquals(listOf("pick", "write place", "written place"), steps)
    }
}
