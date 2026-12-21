package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassLifecycleActionsTest {
    private val archiveCalls = mutableListOf<Pair<String, Boolean>>()
    private val restoredClasses = mutableListOf<SchoolClass>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private var archiveResult: Option<Unit> = Some(Unit)
    private var deleteResult: Either<DeleteClassError, SchoolClass> = nineB.right()

    private val sut = ClassLifecycleActions(
        setClassArchived = { id, archived ->
            archiveCalls += id to archived
            archiveResult
        },
        deleteClass = { deleteResult },
        restoreClass = {
            restoredClasses += it
            Some(Unit)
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

    @Test
    fun delete_right_undoRestoresSnapshot() = runTest {
        assertTrue(sut.delete("9b", "9b"))

        assertEquals(listOf("classDeleted:9b"), snackbars.texts)
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf(nineB), restoredClasses)
    }

    @Test
    fun delete_usedByEvaluations_deleteClassFailed() = runTest {
        deleteResult = DeleteClassError.UsedByEvaluations(2).left()
        assertFalse(sut.delete("9b", "9b"))
        assertEquals(listOf("deleteClassFailed"), snackbars.texts)
    }
}
