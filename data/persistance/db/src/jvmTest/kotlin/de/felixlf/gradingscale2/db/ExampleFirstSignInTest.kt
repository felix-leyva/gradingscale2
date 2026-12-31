package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.ExampleData.ENGLISH
import de.felixlf.gradingscale2.db.ExampleData.GERMAN
import de.felixlf.gradingscale2.db.ExampleData.ID
import de.felixlf.gradingscale2.db.ExampleData.ROW
import de.felixlf.gradingscale2.db.ExampleData.editExample
import de.felixlf.gradingscale2.db.ExampleData.gradedCriteria
import de.felixlf.gradingscale2.db.ExampleData.installApp
import de.felixlf.gradingscale2.db.ExampleData.installed
import de.felixlf.gradingscale2.db.ExampleData.storedExample
import de.felixlf.gradingscale2.db.ExampleData.useExample
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.OTHER_DATA
import de.felixlf.gradingscale2.db.SetupData.TEACHER_DATA
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** The first sign-in of a new install, which has the example rubric (#395), over real tables and with the real sync service. */
class ExampleFirstSignInTest {
    /** Both devices and the server agree, and no device has anything to tell the teacher. */
    private suspend fun SetupDevice.assertQuietlyInSync(laptop: SyncWorld) {
        assertInSync("uid-1")
        laptop.catchUp()
        assertInSync("uid-1")
        assertEquals(world.storedExample(), laptop.storedExample())
        listOf(world, laptop).forEach { assertEquals(emptyList(), it.notices.observe().first(), it.deviceId) }
    }

    /** Row 4 (Q1): the account decides, as about the built-in scales. */
    @Test
    fun a_filled_account_without_the_example_takes_it_from_the_new_device_without_a_question() = setupTest {
        val laptop = fill()
        installApp(GERMAN)
        val server = serverData()

        openApp()
        settle()

        assertEquals(listOf("r1"), names("rubric", "id"))
        assertEquals(listOf("scale-a"), names("grade_scale", "id"))
        assertEquals(server, serverData())
        assertQuietlyInSync(laptop)
    }

    @Test
    fun an_example_that_the_account_has_deleted_goes_too() = setupTest {
        val laptop = fill {
            storeTeacherData()
            installApp(GERMAN, sortKey = 1)
        }
        laptop.daos.rubricDao.deleteRubric(ID)
        laptop.catchUp()
        installApp(GERMAN)
        val deleted = laptop.serverRow(ROW)
        assertNotEquals<Any?>(JsonNull, deleted["deletedAt"])

        openApp()
        settle()

        assertEquals(listOf("r1"), names("rubric", "id"))
        assertEquals(deleted, laptop.serverRow(ROW))
        assertQuietlyInSync(laptop)
    }

    @Test
    fun the_example_of_the_account_is_the_only_one_in_whatever_language() {
        listOf(GERMAN to GERMAN, GERMAN to ENGLISH, ENGLISH to GERMAN).forEach { (here, there) ->
            setupTest {
                val laptop = fill {
                    storeTeacherData()
                    installApp(there, sortKey = 1)
                }
                installApp(here)
                val server = serverData()

                openApp()
                settle()

                assertEquals(listOf(ID, "r1"), names("rubric", "id"))
                assertEquals(there.installed.name, world.storedExample()?.name)
                assertEquals(listOf("builtin-1", "builtin-2", "scale-a"), names("grade_scale", "id"))
                assertEquals(server, serverData(), "nothing was sent")
                assertQuietlyInSync(laptop)
            }
        }
    }

    @Test
    fun a_new_account_gets_the_example_and_a_second_device_in_another_language_takes_it() {
        val server = FakeSyncServer()
        setupTest(server) {
            installApp(GERMAN)
            openApp()
            settle()
            assertInSync("uid-1")
        }
        setupTest(server, deviceId = "tablet") {
            installApp(ENGLISH)

            openApp()
            settle()

            assertEquals(GERMAN.installed.name, world.storedExample()?.name)
            assertEquals(listOf(ID), names("rubric", "id"))
            assertEquals(listOf("builtin-1", "builtin-2"), names("grade_scale", "id"))
            assertInSync("uid-1")
        }
    }

    @Test
    fun the_question_counts_only_work_of_the_teacher_and_combining_leaves_one_example() = setupTest {
        val laptop = fill {
            storeTeacherData()
            installApp(ENGLISH, sortKey = 1)
        }
        world.storeOtherData()
        installApp(GERMAN)
        openApp()

        val question = question<SyncSetupQuestion.BothHaveData>()
        assertEquals(OTHER_DATA, question.here)
        assertEquals(TEACHER_DATA, question.inAccount)
        assertEquals(SyncSetupAnswer.Done, setup.combine(question))
        settle()

        assertEquals(listOf(ID, "r1", "rp"), names("rubric", "id"))
        assertEquals(ENGLISH.installed.name, world.storedExample()?.name)
        assertEquals(listOf("builtin-1", "builtin-2", "scale-a", "scale-p"), names("grade_scale", "id"))
        assertQuietlyInSync(laptop)
    }

    /** Row 7. The account has nothing of the teacher, so nobody is asked. */
    @Test
    fun an_example_edited_here_replaces_the_untouched_one_on_every_device() = setupTest {
        val laptop = fill { installApp(ENGLISH, sortKey = 1) }
        installApp(GERMAN)
        world.editExample { copy(name = "Referat") }

        openApp()
        settle()

        assertEquals(listOf("Referat"), names("rubric"))
        assertQuietlyInSync(laptop)
        assertEquals("Referat", laptop.storedExample()?.name)
    }

    @Test
    fun an_example_edited_there_replaces_the_untouched_one_here() = setupTest {
        val laptop = fill {
            installApp(ENGLISH, sortKey = 1)
            editExample { copy(name = "Our talk") }
        }
        installApp(GERMAN)

        openApp()
        settle()

        assertEquals(listOf("Our talk"), names("rubric"))
        assertQuietlyInSync(laptop)
    }

    /** Edited on both sides: neither edit may be lost, so this stays a question and a copy. */
    @Test
    fun an_example_edited_on_both_sides_is_kept_twice() = setupTest {
        val laptop = fill {
            installApp(ENGLISH, sortKey = 1)
            editExample { copy(name = "Our talk") }
        }
        installApp(GERMAN)
        world.editExample { copy(name = "Referat") }
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("Our talk", "Referat"), names("rubric"))
        assertEquals("Our talk", world.storedExample()?.name)
        assertQuietlyInSync(laptop)
        assertEquals(2, laptop.daos.rubricDao.getRubrics().first().size)
    }

    /** Row 6: the evaluation stays on it, as the ids are equal. */
    @Test
    fun an_example_graded_with_here_meets_the_same_one_of_the_account() = setupTest {
        val laptop = fill { installApp(GERMAN, sortKey = 1) }
        installApp(GERMAN)
        world.useExample("own")

        openApp()
        settle()

        assertEquals(listOf(ID), names("rubric", "id"))
        assertEquals(setOf("$ID-c1", "$ID-c2"), world.gradedCriteria("own-e"))
        assertQuietlyInSync(laptop)
        assertEquals(setOf("$ID-c1", "$ID-c2"), laptop.gradedCriteria("own-e"))
    }

    /** The example then counts as the teacher's, which costs a question and nothing else. */
    @Test
    fun a_file_that_cannot_be_read_does_not_keep_anybody_from_signing_in() = setupTest {
        installApp(GERMAN)
        areExamplesUnreadable = true

        openApp()
        settle()

        assertEquals("uid-1", ownerUid())
        assertEquals(listOf(ID), names("rubric", "id"))
        assertInSync("uid-1")
    }

    @Test
    fun without_the_file_the_example_counts_as_work_and_nothing_goes() = setupTest {
        fill()
        installApp(GERMAN)
        areExamplesUnreadable = true
        openApp()

        val question = question<SyncSetupQuestion.BothHaveData>()
        assertEquals(1, question.here.rubrics)
        assertEquals(SyncSetupAnswer.Done, setup.combine(question))
        settle()

        assertEquals(listOf(ID, "r1"), names("rubric", "id"))
        assertInSync("uid-1")
    }

    @Test
    fun using_the_data_of_the_account_leaves_no_example_behind() = setupTest {
        fill()
        world.storeOtherData()
        installApp(GERMAN)
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.useAccountData(question()))
        settle()

        assertNull(world.storedExample())
        assertFalse(ROW in serverData().jsonObject)
        assertInSync("uid-1")
    }
}
