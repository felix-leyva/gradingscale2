package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.ExampleData.ENGLISH
import de.felixlf.gradingscale2.db.ExampleData.GERMAN
import de.felixlf.gradingscale2.db.ExampleData.ID
import de.felixlf.gradingscale2.db.ExampleData.ROW
import de.felixlf.gradingscale2.db.ExampleData.editExample
import de.felixlf.gradingscale2.db.ExampleData.gradedCriteria
import de.felixlf.gradingscale2.db.ExampleData.installApp
import de.felixlf.gradingscale2.db.ExampleData.installed
import de.felixlf.gradingscale2.db.ExampleData.saveFromEditor
import de.felixlf.gradingscale2.db.ExampleData.storedExample
import de.felixlf.gradingscale2.db.ExampleData.useExample
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The time between the take-over and the first pull of a new device, in which another device sends an edit of the example and
 * the teacher may still have it open here. The example has the same key everywhere, so without the row and its base known
 * here (#395) this device would send its own over that edit.
 */
class ExampleBeforeFirstPullTest {
    /** The device belongs to the account now, and has not read what is in it. */
    private suspend fun SetupDevice.takeOverWithoutPull() {
        openApp(withSync = false)
        pass()
        assertEquals("uid-1", ownerUid())
        assertEquals("0", world.driver.rows("SELECT cursor AS c FROM sync_state").single()["c"] ?: "0", "no pull yet")
        killApp()
    }

    /** The first pull comes with the first start after the take-over. */
    private suspend fun SetupDevice.startApp() {
        openApp()
        settle()
    }

    private suspend fun SetupDevice.assertSameExample(laptop: SyncWorld) {
        assertInSync("uid-1")
        laptop.catchUp()
        laptop.assertInSync()
        assertEquals(world.storedExample(), laptop.storedExample())
    }

    /** The other device edits the example that the account has from [there]; this one is a new install from [here]. */
    private fun anEditOfTheOtherDeviceSurvives(
        here: BundledExample,
        there: BundledExample,
        work: suspend SyncWorld.() -> Unit = {},
    ) = setupTest {
        val laptop = fill { installApp(there, sortKey = 1) }
        installApp(here)
        world.work()
        takeOverWithoutPull()
        laptop.editExample { copy(name = "Our talk") }
        laptop.catchUp()
        val sent = laptop.serverRow(ROW)

        startApp()

        assertEquals("Our talk", world.storedExample()?.name)
        assertEquals(sent, laptop.serverRow(ROW), "this device sent nothing over it")
        assertEquals(listOf(ID), names("rubric", "id"))
        assertSameExample(laptop)
    }

    @Test
    fun an_edit_of_the_same_example_survives() = anEditOfTheOtherDeviceSurvives(here = GERMAN, there = GERMAN)

    @Test
    fun an_edit_of_the_example_in_another_language_survives() = anEditOfTheOtherDeviceSurvives(here = ENGLISH, there = GERMAN)

    @Test
    fun an_edit_of_an_example_that_is_graded_with_here_survives() =
        anEditOfTheOtherDeviceSurvives(here = GERMAN, there = GERMAN) { useExample("own") }

    /** The editor here was open all the time: it knows only the example that was installed. */
    private fun aDraftIsSavedInBetween(
        here: BundledExample,
        draft: Rubric.() -> Rubric,
        edit: (Rubric.() -> Rubric)?,
        check: suspend SetupDevice.(laptop: SyncWorld) -> Unit,
    ) = setupTest {
        val laptop = fill { installApp(GERMAN, sortKey = 1) }
        installApp(here)
        val opened = assertNotNull(world.storedExample())
        takeOverWithoutPull()
        if (edit != null) {
            laptop.editExample(edit)
            laptop.catchUp()
        }
        saveFromEditor(base = opened, draft = opened.draft())

        startApp()

        check(laptop)
        assertEquals(listOf(ID), names("rubric", "id"))
        assertSameExample(laptop)
    }

    @Test
    fun a_draft_saved_before_the_first_pull_is_sent() =
        aDraftIsSavedInBetween(here = GERMAN, draft = { copy(name = "Referat") }, edit = null) {
            assertEquals(GERMAN.installed.copy(name = "Referat").criteria, world.storedExample()?.criteria)
            assertEquals("Referat", world.storedExample()?.name)
        }

    /** The draft holds English texts that the teacher has not touched: only the name is an edit. */
    @Test
    fun of_a_draft_in_another_language_only_the_edit_is_sent() =
        aDraftIsSavedInBetween(here = ENGLISH, draft = { copy(name = "My talk") }, edit = null) {
            val stored = assertNotNull(world.storedExample())
            assertEquals("My talk", stored.name)
            assertEquals(GERMAN.installed.criteria, stored.criteria)
            assertEquals(GERMAN.installed.levelMode, stored.levelMode)
            assertEquals(GERMAN.installed.descriptors.map { it.text }.toSet(), stored.descriptors.map { it.text }.toSet())
        }

    @Test
    fun a_draft_and_an_edit_of_different_parts_are_both_kept() = listOf(GERMAN, ENGLISH).forEach { here ->
        aDraftIsSavedInBetween(here = here, draft = { copy(name = "Referat") }, edit = { copy(subject = "History") }) {
            assertEquals("Referat", world.storedExample()?.name)
            assertEquals("History", world.storedExample()?.subject)
        }
    }

    /** The merge rule for one part changed on both sides: the version that comes to the server last stays, and it is told. */
    @Test
    fun a_draft_of_the_part_that_was_edited_goes_by_the_merge_rule() =
        aDraftIsSavedInBetween(here = GERMAN, draft = { copy(name = "Referat") }, edit = { copy(name = "Our talk", subject = "History") }) {
            assertEquals("Referat", world.storedExample()?.name)
            assertEquals("History", world.storedExample()?.subject)
            val told = world.notices.observe().first().filterIsInstance<SyncNotice.RubricCombined>().single()
            assertEquals(setOf(RubricPart.Name), told.overruled.toSet())
            assertEquals(setOf(RubricPart.Subject), told.taken.toSet())
        }

    /** Rows 3 and 4: the example went here, and what the open editor saves then is the teacher's. */
    private fun aDraftOfAnExampleThatWentIsSent(isDeletedThere: Boolean) = setupTest {
        val laptop = fill {
            storeTeacherData()
            if (isDeletedThere) installApp(GERMAN, sortKey = 1)
        }
        if (isDeletedThere) {
            laptop.daos.rubricDao.deleteRubric(ID)
            laptop.catchUp()
        }
        installApp(GERMAN)
        val opened = assertNotNull(world.storedExample())
        takeOverWithoutPull()
        assertNull(world.storedExample())
        saveFromEditor(base = opened, draft = opened.copy(name = "Referat"))

        startApp()

        assertEquals("Referat", world.storedExample()?.name)
        assertSameExample(laptop)
        assertEquals("Referat", laptop.storedExample()?.name)
    }

    @Test
    fun a_draft_of_an_example_that_the_account_deleted_is_sent() = aDraftOfAnExampleThatWentIsSent(isDeletedThere = true)

    @Test
    fun a_draft_of_an_example_that_the_account_never_had_is_sent() = aDraftOfAnExampleThatWentIsSent(isDeletedThere = false)

    /** Row 7 and its known limit: the evaluation of the third device was not in the account when this one looked. */
    @Test
    fun an_unsent_evaluation_of_a_third_device_keeps_its_grades_or_lists_them() = setupTest {
        val laptop = fill { installApp(GERMAN, sortKey = 1) }
        val tablet = otherDevice(name = "tablet")
        tablet.catchUp()
        tablet.useExample("third")
        installApp(GERMAN)
        val rest = "$ID-c2"
        world.editExample {
            copy(
                name = "Referat",
                criteria = criteria.filter { it.id == rest }.map { it.copy(weight = 1.0) }.toPersistentList(),
                descriptors = descriptors.filter { it.criterionId == rest }.toPersistentList(),
            )
        }

        startApp()
        tablet.catchUp()

        assertEquals("Referat", tablet.storedExample()?.name)
        assertEquals(setOf(rest), tablet.gradedCriteria("third-e"))
        val aside = tablet.inStore { setAsideGrades.all() }.map { it.grade.criterionId to it.studentName }
        assertEquals(setOf("$ID-c1" to "Pupil third a", "$ID-c1" to "Pupil third b"), aside.toSet())
        assertEquals(1, tablet.notices.observe().first().filterIsInstance<SyncNotice.GradesSetAside>().size)
        killApp()
        startApp()
        laptop.catchUp()
        listOf(world, laptop).forEach { device ->
            assertEquals(setOf(rest), device.gradedCriteria("third-e"), device.deviceId)
        }
        assertEquals(2, laptop.driver.rows("SELECT * FROM criterion_grade").size)
    }

    /**
     * Known limit 3 of `core/sync/AGENTS.md`: the account was empty at the look, so there was nothing to know, and the
     * untouched example here goes over the edited one. A change of this result is welcome, but has to be a decision.
     */
    @Test
    fun the_example_here_wins_if_the_account_was_empty_at_the_look() = setupTest {
        installApp(GERMAN)
        takeOverWithoutPull()
        val laptop = otherDevice()
        laptop.installApp(ENGLISH, sortKey = 1)
        laptop.editExample { copy(name = "Our talk") }
        laptop.catchUp()

        startApp()

        assertEquals(GERMAN.installed.name, world.storedExample()?.name)
        assertSameExample(laptop)
    }
}
