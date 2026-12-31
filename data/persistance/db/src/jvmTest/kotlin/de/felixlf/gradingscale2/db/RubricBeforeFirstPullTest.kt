package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.rubric1
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * As [ExampleBeforeFirstPullTest], for a rubric of the teacher that both sides have and that only stands elsewhere in the
 * list (#433), such as after a sign-out that kept the data.
 */
class RubricBeforeFirstPullTest {
    private suspend fun SyncWorld.storeRubricAt(place: Long) {
        storeTeacherData()
        driver.sql("UPDATE rubric SET sort_key = $place WHERE id = 'r1'")
    }

    private suspend fun SyncWorld.edit(change: Rubric.() -> Rubric) =
        daos.rubricDao.upsertRubric(checkNotNull(storedRubric()).change()).assertWritten()

    private suspend fun SyncWorld.storedRubric(): Rubric? = daos.rubricDao.getRubricById("r1").first()

    /** What hangs on the rubric, as it is stored. */
    private suspend fun SetupDevice.gradedRows() =
        listOf("evaluation", "evaluation_student", "criterion_grade").map { world.driver.rows("SELECT * FROM $it") }

    /** The device belongs to the account now, and has not read what is in it. */
    private suspend fun SetupDevice.combineWithoutPull() {
        openApp(withSync = false)
        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        pass()
        assertEquals("uid-1", ownerUid())
        assertEquals("0", world.driver.value("SELECT cursor FROM sync_state") ?: "0", "no pull yet")
        killApp()
    }

    /** The first pull comes with the first start after the take-over. */
    private suspend fun SetupDevice.startApp() {
        openApp()
        settle()
    }

    private suspend fun SetupDevice.assertSameRubric(laptop: SyncWorld) {
        assertEquals(listOf("r1"), names("rubric", "id"))
        assertEquals("0.81", world.driver.value("SELECT exact_percent FROM criterion_grade"))
        assertInSync("uid-1")
        laptop.catchUp()
        laptop.assertInSync()
        assertEquals(world.storedRubric(), laptop.storedRubric())
    }

    @Test
    fun an_edit_of_a_rubric_that_only_stands_elsewhere_survives() = setupTest {
        val laptop = fill { storeRubricAt(place = 1) }
        world.storeRubricAt(place = 77)
        combineWithoutPull()
        val edited = rubric1.copy(
            name = "Our essay",
            descriptors = rubric1.descriptors.map { if (it.criterionId == "c2") it.copy(text = "Very plain") else it }.toPersistentList(),
        )
        laptop.edit { edited }
        laptop.catchUp()
        val sent = laptop.serverRow(ROW)

        startApp()

        assertEquals("Our essay", world.storedRubric()?.name)
        assertEquals(edited.descriptors.toSet(), world.storedRubric()?.descriptors?.toSet())
        assertEquals(sent, laptop.serverRow(ROW), "this device sent nothing over it")
        assertSameRubric(laptop)
    }

    @Test
    fun an_edit_here_and_one_there_are_both_kept() = setupTest {
        val laptop = fill { storeRubricAt(place = 1) }
        world.storeRubricAt(place = 77)
        combineWithoutPull()
        laptop.edit { copy(name = "Our essay") }
        laptop.catchUp()
        world.edit { copy(subject = "History") }

        startApp()

        assertEquals("Our essay", world.storedRubric()?.name)
        assertEquals("History", world.storedRubric()?.subject)
        assertSameRubric(laptop)
    }

    @Test
    fun a_rubric_that_only_stands_elsewhere_keeps_its_grades_and_is_not_sent() = setupTest {
        val laptop = fill { storeRubricAt(place = 1) }
        world.storeRubricAt(place = 77)
        val before = gradedRows()
        val sent = laptop.serverRow(ROW)
        combineWithoutPull()

        startApp()

        assertEquals("1", world.driver.value("SELECT sort_key FROM rubric"))
        assertEquals(before, gradedRows())
        assertEquals(sent, laptop.serverRow(ROW))
        assertSameRubric(laptop)
    }

    private companion object {
        const val ROW = "rubrics~r1"
    }
}
