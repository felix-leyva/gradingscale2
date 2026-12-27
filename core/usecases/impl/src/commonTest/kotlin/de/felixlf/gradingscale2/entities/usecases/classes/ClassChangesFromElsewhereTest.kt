package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeSchoolClassDao
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A student added elsewhere (written past the repository, like sync does) stays in the class (#114). The class reads are
 * outdated on purpose, so a command that wrote a list it had read before would drop Mia.
 */
class ClassChangesFromElsewhereTest {

    private val nineB = schoolClass("class-9b", "9b", lena, anna)

    /** 9b holds Lena and Anna; then Mia is added elsewhere, while reads still show the class without them. */
    private suspend fun TestScope.miaAddedElsewhere(): ClassesTestHarness = ClassesTestHarness(this).apply {
        state.snapshot.value = FakeRubricSnapshot(
            students = persistentListOf(lena, anna, mia, jonas),
            classes = persistentListOf(nineB),
        )
        FakeSchoolClassDao(state).addMembers(nineB.id, listOf(mia.id), emptyList())
        classDao.staleRead = nineB
    }

    @Test
    fun add_keeps_the_student_added_elsewhere() = runTest {
        val harness = miaAddedElsewhere()

        harness.addMembers(nineB.id, listOf(jonas.id), emptyList())

        assertEquals(listOf("lena", "anna", "mia", "jonas"), harness.memberIds(nineB.id))
    }

    @Test
    fun add_of_the_same_student_adds_nothing_and_offers_no_undo() = runTest {
        val harness = miaAddedElsewhere()

        val added = harness.addMembers(nineB.id, listOf(mia.id), emptyList())

        assertEquals(Some(0), added.map { it.count })
        assertEquals(listOf("lena", "anna", "mia"), harness.memberIds(nineB.id))
    }

    @Test
    fun remove_restore_and_undo_keep_the_student_added_elsewhere() = runTest {
        val harness = miaAddedElsewhere()

        val removed = harness.removeMember(nineB.id, anna.id).getOrNull()!!
        assertEquals(listOf("lena", "mia"), harness.memberIds(nineB.id))

        harness.restoreMember(removed)
        assertEquals(listOf("lena", "mia", "anna"), harness.memberIds(nineB.id))

        val added = harness.addMembers(nineB.id, listOf(jonas.id), emptyList()).getOrNull()!!
        harness.undoAdd(added)
        assertEquals(listOf("lena", "mia", "anna"), harness.memberIds(nineB.id))
    }

    /** A second Undo, or sync, brings the class back while this Undo is on its way to the store. */
    @Test
    fun restore_keeps_the_class_that_came_back_meanwhile() = runTest {
        val harness = ClassesTestHarness(this)
        harness.state.snapshot.value = FakeRubricSnapshot(students = persistentListOf(lena, anna, mia))
        harness.classDao.holdNextWrite()
        val restore = async { harness.restoreClass(nineB) }
        runCurrent()
        val cameBack = nineB.copy(name = "10b", studentIds = persistentListOf(mia.id))
        FakeSchoolClassDao(harness.state).upsertClass(cameBack)
        harness.state.writes.clear()

        harness.classDao.release()

        assertEquals(None, restore.await())
        assertEquals(cameBack, harness.schoolClass(nineB.id))
        assertTrue(harness.state.writes.isEmpty())
    }

    @Test
    fun rename_and_archive_keep_the_student_added_elsewhere() = runTest {
        val harness = miaAddedElsewhere()

        harness.renameClass(nineB.id, "10b")
        harness.setArchived(nineB.id, archived = true)

        assertEquals(
            nineB.copy(name = "10b", archived = true, studentIds = persistentListOf("lena", "anna", "mia")),
            harness.schoolClass(nineB.id),
        )
    }
}
