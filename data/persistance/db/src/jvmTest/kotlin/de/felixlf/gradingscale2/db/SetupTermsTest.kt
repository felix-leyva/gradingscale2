package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.AcceptedTerms.acceptTerms
import de.felixlf.gradingscale2.db.AcceptedTerms.forgetTerms
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.StudentDataTerms
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** No data gets an owner and no row is sent before the teacher accepts the terms for students' data (#476). */
class SetupTermsTest {
    private val writes = setOf(
        StoppableTransport.PUSH,
        StoppableTransport.DEVICE,
        StoppableTransport.DEVICE_REMOVAL,
        StoppableTransport.TERMS,
    )

    private fun SetupDevice.writesOf(uid: String) = requests.filter { it.substringBefore(' ') == uid && it.substringAfter(' ') in writes }

    private fun SetupDevice.account(uid: String): JsonElement = world.server.read("users/$uid")

    private fun SetupDevice.acceptedVersion(uid: String = "uid-1"): Int? =
        world.server.read(AcceptedTerms.path(uid)).takeIf { it != JsonNull }?.jsonObject?.get("v")?.jsonPrimitive?.int

    private fun SetupDevice.terms() = question<SyncSetupQuestion.AcceptTerms>()

    /** Opens the app at the question about the terms: for a replacement after the teacher has agreed to it. */
    private suspend fun SetupDevice.openAtTerms(flow: SetupFlow): JsonElement? {
        val old = flow.prepare(this)
        world.server.forgetTerms(flow.owner)
        requests.clear()
        openApp()
        if (flow == SetupFlow.Replace) assertEquals(SyncSetupAnswer.AnotherQuestion, setup.replaceOtherData(question()))
        pass()
        assertEquals(flow.owner, terms().accountUid)
        return old
    }

    /** Accepts, and answers the question which was there before the terms were. */
    private suspend fun SetupDevice.acceptAndAnswer(flow: SetupFlow) {
        val answer = setup.acceptTerms(terms())
        val isAskedMore = flow == SetupFlow.Combine || flow == SetupFlow.UseAccount
        assertEquals(if (isAskedMore) SyncSetupAnswer.AnotherQuestion else SyncSetupAnswer.Done, answer, "$flow")
        if (isAskedMore) checkNotNull(flow.answer(question())).invoke(setup)
    }

    @Test
    fun every_way_to_an_owner_waits_for_the_terms_and_then_ends_in_sync() = SetupFlow.entries.forEach { flow ->
        setupTest {
            val old = openAtTerms(flow)
            val before = dump()
            val account = account(flow.owner)
            val asked = requests.size

            pass(30.minutes)

            assertEquals(asked, requests.size, "$flow: an open question asks nobody")
            assertEquals(emptyList(), writesOf(flow.owner), "$flow")
            assertEquals(before, dump(), "$flow")
            assertEquals(account, account(flow.owner), "$flow")
            assertNotEquals(flow.owner, ownerUid(), "$flow")

            acceptAndAnswer(flow)
            settle()

            assertEquals(StudentDataTerms.VERSION, acceptedVersion(flow.owner), "$flow")
            assertEquals("${flow.owner} ${StoppableTransport.TERMS}", writesOf(flow.owner).first(), "$flow")
            assertEquals(flow.students, names("student"), "$flow")
            assertInSync(flow.owner, "$flow")
            old?.let { assertEquals(it, serverData("uid-1"), "$flow") }
        }
    }

    /** Nothing may go while the terms are open: neither with "replace" nor before it. */
    @Test
    fun agreeing_to_replace_removes_nothing_before_the_terms_are_accepted() = setupTest {
        SetupFlow.Replace.prepare(this)
        world.server.forgetTerms("uid-2")
        openApp()
        val asked = question<SyncSetupQuestion.DataOfOtherAccount>()
        val before = dump()

        assertEquals(SyncSetupAnswer.AnotherQuestion, setup.replaceOtherData(asked))

        assertEquals(asked, terms().after)
        assertEquals(before, dump())
        assertEquals("uid-1", ownerUid())
    }

    /** The teacher put the terms off and agreed again later: the engine still stands at the same question then. */
    @Test
    fun replace_can_be_agreed_to_again_while_the_terms_are_open() = setupTest {
        openAtTerms(SetupFlow.Replace)
        val asked = checkNotNull(terms().after)

        assertEquals(SyncSetupAnswer.AnotherQuestion, setup.replaceOtherData(asked))
        assertEquals(SyncSetupAnswer.Done, setup.acceptTerms(terms()))
        settle()

        assertEquals("uid-2", ownerUid())
        assertInSync("uid-2")
    }

    @Test
    fun a_change_made_while_the_terms_are_open_is_asked_about_before_anything_is_replaced() = setupTest {
        openAtTerms(SetupFlow.Replace)
        val shown = terms()
        world.saveStudent("later", "Later")
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.acceptTerms(shown))

        assertEquals(checkNotNull(shown.after).unsentChanges + 1, question<SyncSetupQuestion.DataOfOtherAccount>().unsentChanges)
        assertEquals(before, dump())
        assertEquals("uid-1", ownerUid())
        assertEquals(SyncSetupAnswer.Done, setup.replaceOtherData(question()), "The terms are accepted by now")
    }

    @Test
    fun a_second_device_of_the_account_is_not_asked() = setupTest {
        openAtTerms(SetupFlow.Upload)
        setup.acceptTerms(terms())
        settle()
        val accepted = world.server.read(AcceptedTerms.path("uid-1"))

        setupTest(world.server, deviceId = "tablet") {
            openApp()
            settle()

            assertTrue(shown.none { it is SyncSetupState.Asks })
            assertEquals(accepted, world.server.read(AcceptedTerms.path("uid-1")), "never written again")
            assertInSync("uid-1")
        }
    }

    /** What counts is the last answer of a look, not the one before its pages. */
    @Test
    fun an_acceptance_that_arrives_while_the_account_is_read_is_enough() = setupTest {
        world.storeTeacherData()
        world.server.forgetTerms()
        after = { if (it == StoppableTransport.PULL) world.server.acceptTerms() }

        openApp()
        settle()

        assertTrue(shown.none { it is SyncSetupState.Asks })
        assertInSync("uid-1")
    }

    /** The data kept its owner: this is no first synchronisation. */
    @Test
    fun the_account_of_the_data_is_not_asked() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        accounts.signOut()
        pass()
        world.server.forgetTerms()
        accounts.signInAs("uid-1")
        settle()

        assertTrue(shown.none { it is SyncSetupState.Asks })
    }

    /** Deleting an account takes its acceptance along, and a new one has another uid. */
    @Test
    fun a_new_account_of_the_same_teacher_is_asked() = setupTest {
        world.storeTeacherData()
        openApp()
        settle()
        world.server.write("users/uid-1", JsonNull)
        accounts.signOut()
        pass()
        accounts.signInAs("uid-2")
        pass()

        setup.replaceOtherData(question())

        assertEquals("uid-2", terms().accountUid)
    }

    @Test
    fun nothing_is_asked_before_the_address_is_confirmed() = setupTest {
        world.server.forgetTerms()
        accounts.signInAs("uid-1", emailVerified = false)

        openApp()
        pass(30.minutes)

        assertEquals(SyncSetupState.WaitsForEmail, state)
        assertEquals(emptyList(), requests)
    }

    @Test
    fun offline_nothing_is_accepted_and_the_terms_are_asked_again_once_the_server_answers() = setupTest {
        openAtTerms(SetupFlow.Upload)
        val before = dump()
        val shown = terms()
        world.network.setOnline(false)

        assertEquals(SyncSetupAnswer.NotNow, setup.acceptTerms(shown))

        assertEquals(SyncSetupState.NotNow(SetupObstacle.Offline), state)
        assertEquals(before, dump())
        assertNull(acceptedVersion())
        world.network.setOnline(true)
        pass(5.minutes)
        assertEquals(shown, terms())
    }

    /** The network goes at the write itself: the look before it was fine. */
    @Test
    fun a_write_that_does_not_arrive_takes_nothing() = setupTest {
        openAtTerms(SetupFlow.Upload)
        val before = dump()
        this.before = { if (it == StoppableTransport.TERMS) world.network.setOnline(false) }

        assertEquals(SyncSetupAnswer.NotNow, setup.acceptTerms(terms()))

        assertEquals(SyncSetupState.NotNow(SetupObstacle.Offline), state)
        assertEquals(before, dump())
        assertNull(acceptedVersion())
    }

    @Test
    fun an_acceptance_whose_answer_was_lost_is_found_by_the_next_look() = setupTest {
        openAtTerms(SetupFlow.Upload)
        after = { if (it == StoppableTransport.TERMS) error("the answer is lost") }

        assertEquals(SyncSetupAnswer.NotNow, setup.acceptTerms(terms()))
        assertNull(ownerUid())
        assertEquals(StudentDataTerms.VERSION, acceptedVersion())
        after = {}
        pass(10.minutes)
        settle()

        assertEquals(1, requests.count { it.endsWith(" ${StoppableTransport.TERMS}") })
        assertInSync("uid-1")
    }

    @Test
    fun an_app_that_is_killed_after_the_write_goes_on_without_asking_for_the_terms_again() = SetupFlow.entries.forEach { flow ->
        setupTest {
            openAtTerms(flow)
            val before = dump()
            after = { if (it == StoppableTransport.TERMS) dieHere() }
            val shown = terms()
            answer { acceptTerms(shown) }
            pass()
            assertEquals(false, isRunning)
            assertEquals(before, dump(), "$flow")
            after = {}

            flow.finish(this, "$flow")

            assertTrue(this.shown.none { it is SyncSetupState.Asks && it.question is SyncSetupQuestion.AcceptTerms }, "$flow")
            assertEquals(flow.students, names("student"), "$flow")
            assertInSync(flow.owner, "$flow")
        }
    }

    /** Before the answer, and between the look and the write: the rules refuse the write then. */
    @Test
    fun an_account_that_is_being_deleted_takes_no_acceptance() = listOf(false, true).forEach { isDuringAnswer ->
        setupTest {
            openAtTerms(SetupFlow.Upload)
            val before = dump()
            val mark = { world.server.write("accountState/uid-1/deleting", JsonPrimitive(1)) }
            if (isDuringAnswer) this.before = { if (it == StoppableTransport.TERMS) mark() } else mark()

            assertEquals(SyncSetupAnswer.NotNow, setup.acceptTerms(terms()))
            pass(5.minutes)

            assertEquals(SyncSetupState.NotNow(SetupObstacle.Paused(SyncPause.ACCOUNT_DELETED)), state)
            assertNull(acceptedVersion())
            assertEquals(before, dump())
            assertNull(ownerUid())
        }
    }

    @Test
    fun accepting_after_the_sign_out_or_as_another_account_does_nothing() = setupTest {
        openAtTerms(SetupFlow.Upload)
        val shown = terms()
        val before = dump()
        accounts.signOut()
        pass()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.acceptTerms(shown))
        world.server.forgetTerms("uid-2")
        accounts.signInAs("uid-2")
        pass()
        assertEquals(SyncSetupAnswer.AskedAgain, setup.acceptTerms(shown))

        assertEquals("uid-2", terms().accountUid)
        assertEquals(emptyList(), writesOf("uid-1") + writesOf("uid-2"))
        assertEquals(before, dump())
    }

    /** Another device accepted while the question was open here: the version is not written a second time. */
    @Test
    fun an_acceptance_of_another_device_is_taken_as_it_is() = setupTest {
        openAtTerms(SetupFlow.Upload)
        world.server.acceptTerms()
        val accepted = world.server.read(AcceptedTerms.path("uid-1"))

        assertEquals(SyncSetupAnswer.Done, setup.acceptTerms(terms()))
        settle()

        assertEquals(accepted, world.server.read(AcceptedTerms.path("uid-1")))
        assertInSync("uid-1")
    }

    /** The teacher can go away from the other data as long as nothing is replaced. */
    @Test
    fun signing_out_at_the_terms_leaves_both_sides_as_they_were() = setupTest {
        val old = openAtTerms(SetupFlow.Replace)
        val before = dump()

        accounts.signOut()
        pass()

        assertEquals(SyncSetupState.Off, state)
        assertEquals(before, dump())
        assertEquals(old, serverData("uid-1"))
        assertNull(acceptedVersion("uid-2"))
    }
}
