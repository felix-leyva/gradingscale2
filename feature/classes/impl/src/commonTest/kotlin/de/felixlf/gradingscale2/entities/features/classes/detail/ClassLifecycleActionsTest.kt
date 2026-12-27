package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassLifecycleActionsTest {
    private val archiveCalls = mutableListOf<Pair<String, Boolean>>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private var archiveResult: Option<Unit> = Some(Unit)

    private val sut = ClassLifecycleActions(
        setClassArchived = { id, archived ->
            archiveCalls += id to archived
            archiveResult
        },
        showTextSnackbar = snackbars.recorder(),
        texts = FakeClassesTexts,
    )

    @Test
    fun archive_writes_andUndoRestores() = runTest {
        assertTrue(sut.setArchived("9b", "9b", archived = true))

        assertEquals(listOf("classArchived:9b"), snackbars.texts)
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf("9b" to true, "9b" to false), archiveCalls)
    }

    @Test
    fun restore_restoredText_andUndoArchivesAgain() = runTest {
        assertTrue(sut.setArchived("9b", "9b", archived = false))

        assertEquals(listOf("classRestored:9b"), snackbars.texts)
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf("9b" to false, "9b" to true), archiveCalls)
    }

    @Test
    fun archive_none_saveFailed() = runTest {
        archiveResult = None
        assertFalse(sut.setArchived("9b", "9b", archived = true))
        assertEquals(listOf("saveFailed"), snackbars.texts)
    }
}
