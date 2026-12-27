package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.mia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.sofia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withClasses
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.QuickAddAction
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassMemberActionsTest {
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private val undoneAdds = mutableListOf<AddedClassMembers>()
    private val restored = mutableListOf<RemovedClassMember>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private val removed = RemovedClassMember("9b", mia)
    private var addResult: Option<AddedClassMembers> = Some(AddedClassMembers("9b", persistentListOf("sofia"), persistentListOf()))
    private var removeResult: Either<RemoveClassMemberError, RemovedClassMember> = removed.right()
    private var restoreResult: Option<Unit> = Some(Unit)

    private val sut = ClassMemberActions(
        addClassMembers = { classId, ids, names ->
            adds += Triple(classId, ids.toList(), names.toList())
            addResult
        },
        undoAddClassMembers = {
            undoneAdds += it
            Some(Unit)
        },
        removeClassMember = { _, _ -> removeResult },
        restoreClassMember = {
            restored += it
            restoreResult
        },
        showTextSnackbar = snackbars.recorder(),
        texts = FakeClassesTexts,
    )

    @Test
    fun add_existing_writesId_andUndoRemovesIt() = runTest {
        assertTrue(sut.add("9b", "9b", QuickAddAction.AddExisting(withClasses(sofia))))

        assertEquals(listOf(Triple("9b", listOf("sofia"), emptyList<String>())), adds)
        assertEquals(listOf("memberAdded:Sofia Wolf:9b:false"), snackbars.texts)
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf(addResult.getOrNull()!!), undoneAdds)
    }

    @Test
    fun add_new_writesName() = runTest {
        addResult = Some(AddedClassMembers("9b", persistentListOf("n1"), persistentListOf(Student("n1", "So"))))
        assertTrue(sut.add("9b", "9b", QuickAddAction.AddNew("So")))

        assertEquals(listOf(Triple("9b", emptyList<String>(), listOf("So"))), adds)
        assertEquals(listOf("memberAdded:So:9b:true"), snackbars.texts)
    }

    @Test
    fun add_someEmpty_clearsWithoutSnackbar() = runTest {
        addResult = Some(AddedClassMembers("9b", persistentListOf(), persistentListOf()))
        assertTrue(sut.add("9b", "9b", QuickAddAction.AddExisting(withClasses(sofia))))
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun add_none_returnsFalse_noSnackbar() = runTest {
        addResult = None
        assertFalse(sut.add("9b", "9b", QuickAddAction.AddNew("So")))
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun reportNotAdded_oneSnackbarWithoutUndo() = runTest {
        sut.reportNotAdded(persistentListOf("So", "Ben"), "9b")

        assertEquals(listOf("namesNotAdded:So|Ben:9b"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun add_blankOrAlreadyInClass_noCall() = runTest {
        assertFalse(sut.add("9b", "9b", QuickAddAction.Blank))
        assertFalse(sut.add("9b", "9b", QuickAddAction.AlreadyInClass(mia)))
        assertTrue(adds.isEmpty())
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun remove_usedAndUnused_texts() = runTest {
        sut.remove("9b", "9b", "mia", "Mia Koch", keepsGrades = true)
        sut.remove("9b", "9b", "mia", "Mia Koch", keepsGrades = false)

        assertEquals(listOf("memberRemoved:Mia Koch:9b:true", "memberRemoved:Mia Koch:9b:false"), snackbars.texts)
    }

    @Test
    fun remove_notMember_noSnackbar() = runTest {
        removeResult = RemoveClassMemberError.NotMember.left()
        sut.remove("9b", "9b", "mia", "Mia Koch", keepsGrades = true)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun remove_failed_saveFailedWithoutUndo() = runTest {
        removeResult = RemoveClassMemberError.Failed.left()
        sut.remove("9b", "9b", "mia", "Mia Koch", keepsGrades = true)
        assertEquals(listOf("saveFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun remove_undo_restoresPayload_failureShowsUndoFailed() = runTest {
        sut.remove("9b", "9b", "mia", "Mia Koch", keepsGrades = true)
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf(removed), restored)

        restoreResult = None
        snackbars.single().onUndo!!.invoke()
        assertEquals(listOf("memberRemoved:Mia Koch:9b:true", "undoFailed"), snackbars.texts)
    }

    @Test
    fun addMany_some_oneSnackbarWithUndo_returnsTrue() = runTest {
        addResult = Some(AddedClassMembers("9b", persistentListOf("sofia", "n1", "n2"), persistentListOf()))
        assertTrue(sut.addMany("9b", "9b", listOf("sofia"), listOf("Nina Hartmann", "Ole Peters")) { false })

        assertEquals(listOf(Triple("9b", listOf("sofia"), listOf("Nina Hartmann", "Ole Peters"))), adds)
        assertEquals(listOf("studentsAdded:3:9b"), snackbars.texts)
        snackbars.single().onUndo?.invoke()
        assertEquals(1, undoneAdds.size)
    }

    @Test
    fun addMany_someEmpty_noSnackbar_returnsTrue() = runTest {
        addResult = Some(AddedClassMembers("9b", persistentListOf(), persistentListOf()))
        assertTrue(sut.addMany("9b", "9b", listOf("sofia"), emptyList()) { true })
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun addMany_none_noSnackbar() = runTest {
        addResult = None
        assertFalse(sut.addMany("9b", "9b", listOf("sofia"), emptyList()) { false })
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun addMany_none_windowClosed_saveFailedWithoutUndo() = runTest {
        addResult = None
        assertFalse(sut.addMany("9b", "9b", listOf("sofia"), emptyList()) { true })
        assertEquals(listOf("saveFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }
}
