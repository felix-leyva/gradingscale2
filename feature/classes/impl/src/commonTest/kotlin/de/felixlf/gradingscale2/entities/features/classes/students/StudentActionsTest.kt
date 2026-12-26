package de.felixlf.gradingscale2.entities.features.classes.students

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.lena
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudentActionsTest {
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private val removals = mutableListOf<Pair<String, String>>()
    private val restoredMembers = mutableListOf<RemovedClassMember>()
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private val undoneAdds = mutableListOf<AddedClassMembers>()
    private val deletes = mutableListOf<Pair<String, Int>>()
    private val restoredStudents = mutableListOf<DeletedStudent>()
    private var removeResult: Either<RemoveClassMemberError, RemovedClassMember> = RemovedClassMember("9b", lena).right()
    private var addResult: Option<AddedClassMembers> = Some(AddedClassMembers("club", persistentListOf("lena"), persistentListOf()))
    private var deleteResult: Either<DeleteStudentError, DeletedStudent> = deleted.right()
    private var undoResult: Option<Unit> = Some(Unit)

    private val sut = StudentActions(
        removeClassMember = { classId, studentId ->
            removals += classId to studentId
            removeResult
        },
        restoreClassMember = {
            restoredMembers += it
            undoResult
        },
        addClassMembers = { classId, ids, names ->
            adds += Triple(classId, ids.toList(), names.toList())
            addResult
        },
        undoAddClassMembers = {
            undoneAdds += it
            undoResult
        },
        deleteStudent = { id, confirmed ->
            deletes += id to confirmed
            deleteResult
        },
        restoreStudent = {
            restoredStudents += it
            undoResult
        },
        showTextSnackbar = snackbars.recorder(),
        texts = FakeClassesTexts,
    )

    @Test
    fun chips_remove_snackbarAndUndoRestores() = runTest {
        sut.removeFromClass("lena", "Lena Hoffmann", "9b", "9b")
        assertEquals(listOf("9b" to "lena"), removals)
        assertEquals(listOf("studentRemovedFrom:Lena Hoffmann:9b"), snackbars.texts)
        snackbars.single().onUndo!!()
        assertEquals(listOf(RemovedClassMember("9b", lena)), restoredMembers)
    }

    @Test
    fun chips_remove_alreadyGone_nothing() = runTest {
        removeResult = RemoveClassMemberError.NotMember.left()
        sut.removeFromClass("lena", "Lena Hoffmann", "9b", "9b")
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun chips_remove_failed_saveFailedWithoutUndo() = runTest {
        removeResult = RemoveClassMemberError.Failed.left()
        sut.removeFromClass("lena", "Lena Hoffmann", "9b", "9b")
        assertEquals(listOf("saveFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun chips_remove_undoFails_undoFailedSnackbar() = runTest {
        undoResult = None
        sut.removeFromClass("lena", "Lena Hoffmann", "9b", "9b")
        snackbars.single().onUndo!!()
        assertEquals(listOf("studentRemovedFrom:Lena Hoffmann:9b", "undoFailed"), snackbars.texts)
    }

    @Test
    fun chips_add_existingStudentOnly_undoRemovesAgain() = runTest {
        sut.addToClass("lena", "Lena Hoffmann", "club", "Spanish club")
        assertEquals(listOf(Triple("club", listOf("lena"), emptyList<String>())), adds)
        assertEquals(listOf("studentAddedTo:Lena Hoffmann:Spanish club"), snackbars.texts)
        snackbars.single().onUndo!!()
        assertEquals(listOf(addResult.getOrNull()), undoneAdds)
    }

    @Test
    fun chips_add_alreadyMember_noSnackbar() = runTest {
        addResult = Some(AddedClassMembers("club", persistentListOf(), persistentListOf()))
        sut.addToClass("lena", "Lena Hoffmann", "club", "Spanish club")
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun chips_add_failure_saveFailedWithoutUndo() = runTest {
        addResult = None
        sut.addToClass("lena", "Lena Hoffmann", "club", "Spanish club")
        assertEquals(listOf("saveFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun chips_add_undoFails_undoFailedSnackbar() = runTest {
        sut.addToClass("lena", "Lena Hoffmann", "club", "Spanish club")
        undoResult = None
        snackbars.single().onUndo!!()
        assertEquals("undoFailed", snackbars.last().text)
    }

    @Test
    fun delete_ungraded_deletedWithUndo() = runTest {
        assertEquals(DeleteOutcome.Deleted, sut.delete("lena", "Lena Hoffmann", 0))
        assertEquals(listOf("lena" to 0), deletes)
        assertEquals(listOf("studentDeleted:Lena Hoffmann"), snackbars.texts)
        snackbars.single().onUndo!!()
        assertEquals(listOf(deleted), restoredStudents)
    }

    @Test
    fun delete_graded_needsConfirmation_noSnackbar() = runTest {
        deleteResult = DeleteStudentError.NeedsConfirmation(2).left()
        assertEquals(DeleteOutcome.NeedsConfirmation(2), sut.delete("lena", "Lena Hoffmann", 0))
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun delete_notFound_gone_noSnackbar() = runTest {
        deleteResult = DeleteStudentError.NotFound.left()
        assertEquals(DeleteOutcome.Gone, sut.delete("lena", "Lena Hoffmann", 2))
        assertEquals(listOf("lena" to 2), deletes)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun delete_writeFailed_failureSnackbar() = runTest {
        deleteResult = DeleteStudentError.WriteFailed.left()
        assertEquals(DeleteOutcome.Failed, sut.delete("lena", "Lena Hoffmann", 2))
        assertEquals(listOf("deleteStudentFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun delete_undoFails_undoFailedSnackbar() = runTest {
        sut.delete("lena", "Lena Hoffmann", 0)
        undoResult = None
        snackbars.single().onUndo!!()
        assertEquals("undoFailed", snackbars.last().text)
    }

    private companion object {
        val deleted = DeletedStudent(lena, persistentListOf(), persistentListOf(), persistentListOf())
    }
}
