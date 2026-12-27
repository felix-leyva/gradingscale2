package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SaveOneByOneTest {
    private val json = ExportFile("a.json", "application/json", "{}")
    private val csv = ExportFile("b.csv", "text/csv", "Ana")
    private val steps = mutableListOf<String>()

    /** The teacher's answer to the dialog of a file. */
    private var answers: Map<ExportFile, Either<ExportSaveStop, String>> = mapOf(json to "one".right(), csv to "two".right())
    private var failures: Map<ExportFile, SaveFailure> = emptyMap()
    private var writeGate: CompletableDeferred<Unit>? = null
    private var taken: List<String> = emptyList()
    private var isSamePlace: (String, String) -> Boolean = { one, other -> one == other }

    private suspend fun save(): ExportSaveResult = saveOneByOne(
        files = listOf(json, csv),
        placeOf = { SavedPlace.Folder(it) },
        pick = { file ->
            steps += "pick ${file.name}"
            answers.getValue(file)
        },
        write = { target, file ->
            steps += "write $target"
            writeGate?.await()
            steps += "written $target"
            failures[file]?.left() ?: SavedExportFile("$target-${file.name}", file.mimeType).right()
        },
        taken = taken,
        isSamePlace = { one, other -> isSamePlace(one, other) },
    )

    private val savedJson = SavedExportFile("one-a.json", "application/json")
    private val savedCsv = SavedExportFile("two-b.csv", "text/csv")

    @Test
    fun eachFileIsWrittenBeforeTheNextDialogOpens() = runTest {
        assertEquals(ExportSaveResult(persistentListOf(savedJson, savedCsv), SavedPlace.Folder("one"), stop = null), save())
        assertEquals(listOf("pick a.json", "write one", "written one", "pick b.csv", "write two", "written two"), steps)
    }

    @Test
    fun aCancelledFirstDialog_opensNoSecondOne() = runTest {
        answers = answers + (json to ExportSaveStop.Cancelled.left())

        assertEquals(ExportSaveResult(persistentListOf(), SavedPlace.Chosen, ExportSaveStop.Cancelled), save())
        assertEquals(listOf("pick a.json"), steps)
    }

    @Test
    fun aCancelledSecondDialog_keepsTheFirstFile() = runTest {
        answers = answers + (csv to ExportSaveStop.Cancelled.left())

        assertEquals(ExportSaveResult(persistentListOf(savedJson), SavedPlace.Folder("one"), ExportSaveStop.Cancelled), save())
    }

    @Test
    fun aFailedFirstWrite_endsIt() = runTest {
        failures = mapOf(json to SaveFailure(ExportSaveStop.NoSpace, isOlderFileIncomplete = true))

        assertEquals(
            ExportSaveResult(persistentListOf(), SavedPlace.Chosen, ExportSaveStop.NoSpace, isOlderFileIncomplete = true),
            save(),
        )
        assertEquals(listOf("pick a.json", "write one", "written one"), steps)
    }

    @Test
    fun aFailedSecondWrite_keepsTheFirstFile() = runTest {
        failures = mapOf(csv to SaveFailure(ExportSaveStop.NoPermission))

        assertEquals(ExportSaveResult(persistentListOf(savedJson), SavedPlace.Folder("one"), ExportSaveStop.NoPermission), save())
    }

    @Test
    fun theSamePlaceTwice_failsWithoutOverwritingTheFirstFile() = runTest {
        answers = answers + (csv to "one".right())

        assertEquals(ExportSaveResult(persistentListOf(savedJson), SavedPlace.Folder("one"), ExportSaveStop.Failed), save())
        assertEquals(listOf("pick a.json", "write one", "written one", "pick b.csv"), steps)
    }

    @Test
    fun whatCountsAsTheSamePlace_isUpToThePlatform() = runTest {
        answers = answers + (csv to "ONE".right())
        isSamePlace = { one, other -> one.equals(other, ignoreCase = true) }

        assertEquals(ExportSaveResult(persistentListOf(savedJson), SavedPlace.Folder("one"), ExportSaveStop.Failed), save())
    }

    @Test
    fun aPlaceTakenEarlier_isNotWritten() = runTest {
        taken = listOf("other", "one")

        assertEquals(ExportSaveResult(persistentListOf(), SavedPlace.Chosen, ExportSaveStop.Failed), save())
        assertEquals(listOf("pick a.json"), steps)
    }

    @Test
    fun aWindowClosedDuringAWrite_letsItFinish_andOpensNoFurtherDialog() = runTest {
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        val export = launch { save() }
        runCurrent()

        export.cancel()
        runCurrent()
        assertEquals(listOf("pick a.json", "write one"), steps)
        gate.complete(Unit)
        export.cancelAndJoin()

        assertEquals(listOf("pick a.json", "write one", "written one"), steps)
    }
}
