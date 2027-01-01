package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.AcceptedTerms.acceptTerms
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.OTHER_DATA
import de.felixlf.gradingscale2.db.SetupData.TEACHER_DATA
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.saveCalculator
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Each line of the table of AC-1 of #116, with the real sync service beside the first sign-in. */
class FirstSignInTest {
    @Test
    fun an_empty_device_and_a_new_account_get_the_shipped_scales_without_a_question() = setupTest {
        openApp()
        settle()

        assertEquals("uid-1", ownerUid())
        assertEquals("phone", deviceId()?.substringBefore('-'))
        assertEquals(listOf("builtin-1", "builtin-2"), names("grade_scale", "id"))
        assertInSync("uid-1")
    }

    @Test
    fun an_empty_device_downloads_a_filled_account_without_a_question() = setupTest {
        val laptop = fill()
        openApp()
        settle()

        assertEquals(listOf("scale-a"), names("grade_scale", "id"))
        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertInSync("uid-1")
        laptop.catchUp()
        assertInSync("uid-1")
    }

    /** The account decides which shipped scales there are: it has rows and not these, so they go (rule 2). */
    @Test
    fun untouched_shipped_scales_of_the_device_go_if_the_account_does_not_have_them() = setupTest {
        fill()
        world.scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED.toImmutableList()).assertWritten()
        selectedScale.value = "builtin-1"

        openApp()
        settle()

        assertEquals(listOf("scale-a"), names("grade_scale", "id"))
        assertNull(selectedScale.value)
        assertInSync("uid-1")
    }

    @Test
    fun own_data_goes_up_to_a_new_account_without_a_question() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()

        assertEquals("uid-1", ownerUid())
        assertInSync("uid-1")
        assertTrue("scale-a" in names("grade_scale", "id"))
        val laptop = otherDevice()
        laptop.catchUp()
        assertInSync("uid-1")
    }

    @Test
    fun own_data_goes_up_to_an_account_with_nothing_but_deletions() = setupTest {
        val laptop = fill { saveStudent("gone", "Gone") }
        laptop.daos.studentDao.deleteStudent("gone").assertWritten()
        laptop.catchUp()
        world.storeTeacherData()

        openApp()
        settle()

        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertInSync("uid-1")
    }

    @Test
    fun own_data_goes_up_to_an_account_with_nothing_but_shipped_scales() = setupTest {
        fill { scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED.toImmutableList()).assertWritten() }
        world.storeTeacherData()

        openApp()
        settle()

        assertEquals(listOf("builtin-1", "builtin-2", "scale-a"), names("grade_scale", "id"))
        assertInSync("uid-1")
    }

    @Test
    fun data_on_both_sides_is_a_question_and_nothing_is_written_before_the_answer() = setupTest {
        fill()
        world.storeOtherData()
        val before = dump()
        val server = serverData()

        openApp()

        val question = question<SyncSetupQuestion.BothHaveData>()
        assertEquals("uid-1", question.accountUid)
        assertEquals(OTHER_DATA, question.here)
        assertEquals(TEACHER_DATA, question.inAccount)
        assertNull(question.lastDevice)
        assertNotNull(question.lastChange)
        assertEquals(before, dump())
        assertEquals(server, serverData())
        val asked = requests.size
        pass(30.minutes)
        assertEquals(asked, requests.size, "An open question asks nobody")
    }

    @Test
    fun combining_keeps_what_both_sides_have_on_both_of_them() = setupTest {
        val laptop = fill()
        world.storeOtherData()
        world.saveCalculator()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("Ada", "Ben", "Pia"), names("student"))
        assertEquals(listOf("scale-a", "scale-p"), names("grade_scale", "id"))
        assertEquals(1, world.driver.rows("SELECT * FROM weighted_grade").size)
        assertInSync("uid-1")
        laptop.catchUp()
        assertInSync("uid-1")
        assertEquals(3, laptop.driver.rows("SELECT * FROM student").size)
    }

    @Test
    fun using_the_account_removes_the_data_of_the_device_but_not_the_calculator() = setupTest {
        val laptop = fill()
        world.storeOtherData()
        world.saveCalculator()
        selectedScale.value = "scale-p"
        val server = serverData()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.useAccountData(question()))
        settle()

        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertEquals(listOf("scale-a"), names("grade_scale", "id"))
        assertEquals(1, world.driver.rows("SELECT * FROM weighted_grade").size)
        assertNull(selectedScale.value)
        assertEquals(server, serverData(), "nothing of the device was sent")
        assertInSync("uid-1")
        laptop.catchUp()
        assertEquals(2, laptop.driver.rows("SELECT * FROM student").size)
    }

    @Test
    fun going_back_from_the_question_leaves_both_sides_as_they_were() = setupTest {
        fill()
        world.storeOtherData()
        val before = dump()
        val server = serverData()
        openApp()
        question<SyncSetupQuestion.BothHaveData>()

        accounts.signOut()
        pass()

        assertEquals(SyncSetupState.Off, state)
        assertEquals(before, dump())
        assertEquals(server, serverData())
    }

    @Test
    fun the_account_of_the_data_needs_no_question() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        val owner = deviceId()
        killApp()
        requests.clear()

        openApp()
        settle()

        assertEquals(owner, deviceId())
        assertEquals(SyncSetupState.Done, state)
    }

    @Test
    fun data_of_another_account_is_a_question_before_any_request() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        accounts.signOut()
        pass()
        world.saveStudent("new", "Added while signed out")
        killApp()
        accounts.signInAs("uid-2")
        requests.clear()

        openApp(withSync = false)

        val question = question<SyncSetupQuestion.DataOfOtherAccount>()
        assertEquals("uid-1", question.ownerUid)
        assertEquals("uid-2", question.accountUid)
        assertEquals("uid-1@example.org", question.ownerEmail)
        assertEquals("uid-2@example.org", question.signedInEmail)
        assertEquals(1, question.unsentChanges)
        assertEquals(emptyList(), requests)
        assertTrue("uid-1@example.org" !in "$question" && "uid-2@example.org" !in "$question")
    }

    /** The question needs no server, but "try again" without one must not offer an answer which cannot be carried out. */
    @Test
    fun a_replacement_which_found_no_server_is_asked_again_only_once_the_server_answers() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        accounts.signOut()
        pass()
        accounts.signInAs("uid-2")
        pass()
        val asked = question<SyncSetupQuestion.DataOfOtherAccount>()
        noticesConnection = false
        world.network.setOnline(false)
        answer { replaceOtherData(asked) }
        pass()
        assertEquals(SyncSetupState.NotNow(SetupObstacle.Offline), state)

        setup.retry()
        pass()
        assertEquals(SyncSetupState.NotNow(SetupObstacle.Offline), state)
        assertEquals("uid-1", ownerUid())

        world.network.setOnline(true)
        setup.retry()
        pass()
        assertEquals(asked.ownerUid, question<SyncSetupQuestion.DataOfOtherAccount>().ownerUid)
    }

    @Test
    fun going_back_from_the_data_of_another_account_keeps_it_with_what_was_not_sent() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        accounts.signOut()
        pass()
        world.saveStudent("new", "Added while signed out")
        accounts.signInAs("uid-2")
        pass()
        question<SyncSetupQuestion.DataOfOtherAccount>()
        val before = dump()

        accounts.signOut()
        pass()
        assertEquals(before, dump())
        accounts.signInAs("uid-1")
        settle()

        assertInSync("uid-1")
        assertTrue("Added while signed out" in names("student"))
    }

    @Test
    fun replacing_removes_everything_of_the_other_account_and_downloads_the_own() = setupTest {
        world.storeTeacherData()
        world.saveCalculator()
        openApp()
        settle()
        accounts.signOut()
        pass()
        world.saveStudent("new", "Added while signed out")
        val serverOfOne = serverData("uid-1")
        fill("uid-2") { storeOtherData() }
        val serverOfTwo = serverData("uid-2")
        selectedScale.value = "scale-a"
        accounts.signInAs("uid-2")
        pass()

        assertEquals(SyncSetupAnswer.Done, setup.replaceOtherData(question()))
        settle()

        assertEquals("uid-2", ownerUid())
        assertEquals(listOf("Pia"), names("student"))
        assertEquals(listOf("scale-p"), names("grade_scale", "id"))
        assertEquals(0, world.driver.rows("SELECT * FROM weighted_grade").size)
        assertNull(selectedScale.value)
        assertEquals(serverOfOne, serverData("uid-1"), "nothing of the old account is touched")
        assertEquals(serverOfTwo, serverData("uid-2"), "nothing of the old data reached the new account")
        assertInSync("uid-2")
    }

    @Test
    fun replacing_for_a_new_account_starts_like_a_new_installation() = setupTest {
        world.server.acceptTerms("uid-2")
        world.storeTeacherData()
        openApp()
        settle()
        accounts.signInAs("uid-2")
        pass()

        assertEquals(SyncSetupAnswer.Done, setup.replaceOtherData(question()))
        settle()

        assertEquals(listOf("builtin-1", "builtin-2"), names("grade_scale", "id"))
        assertEquals(emptyList(), names("student"))
        assertInSync("uid-2")
    }

    @Test
    fun nothing_happens_until_the_address_is_confirmed() = setupTest {
        world.storeTeacherData()
        val before = dump()
        accounts.signInAs("uid-1", emailVerified = false)

        openApp()
        pass(30.minutes)

        assertEquals(SyncSetupState.WaitsForEmail, state)
        assertEquals(emptyList(), requests)
        assertEquals(before, dump())
        assertTrue(accounts.reloads > 0)
        accounts.isLinkOpened = true
        isVisible.value = false
        pass()
        isVisible.value = true
        settle()

        assertEquals("uid-1", ownerUid())
        assertInSync("uid-1")
    }

    @Test
    fun retry_asks_whether_the_address_is_confirmed() = setupTest {
        accounts.signInAs("uid-1", emailVerified = false)
        openApp()
        val asked = accounts.reloads

        setup.retry()
        pass()

        assertEquals(asked + 1, accounts.reloads)
        assertEquals(SyncSetupState.WaitsForEmail, state)
    }

    @Test
    fun another_provider_has_confirmed_the_address_itself() = setupTest {
        accounts.signInAs("uid-1", provider = "google.com", emailVerified = false)
        openApp()
        settle()

        assertEquals("uid-1", ownerUid())
    }

    @Test
    fun a_signed_out_device_does_nothing() = setupTest {
        accounts.signOut()
        openApp()
        pass(10.minutes)

        assertEquals(SyncSetupState.Off, state)
        assertEquals(emptyList(), requests)
        assertNull(ownerUid())
    }
}
