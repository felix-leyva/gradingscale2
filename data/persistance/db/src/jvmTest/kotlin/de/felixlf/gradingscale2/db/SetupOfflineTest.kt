package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A network that goes at any request of a look takes nothing, and the device looks again by itself. */
class SetupOfflineTest {
    private val offline = SyncSetupState.NotNow(SetupObstacle.Offline)

    private enum class Back { Signal, Retry, Wait, Visible }

    private fun requestsOfALook(): Int {
        var count = 0
        setupTest {
            fill()
            openApp(withSync = false)
            count = requests.size
        }
        return count
    }

    @Test
    fun offline_at_each_request_of_a_look_takes_nothing() {
        val requests = requestsOfALook()
        assertTrue(requests >= 6, "$requests requests")
        repeat(requests) { request ->
            setupTest {
                fill()
                var count = 0
                before = { if (count++ == request) world.network.setOnline(false) }
                val before = dump()

                openApp(withSync = false)

                assertEquals(offline, state, "request $request")
                assertEquals(before, dump())
                assertNull(ownerUid())
            }
        }
    }

    /** Nobody is asked anything while the teacher decides, also not when the app comes back or on "retry". */
    @Test
    fun an_open_question_sends_no_request() = setupTest {
        fill()
        world.storeOtherData()
        openApp()
        val question = question<SyncSetupQuestion.BothHaveData>()
        val asked = requests.toList()

        pass(1.hours)
        setup.retry()
        isVisible.value = false
        pass()
        isVisible.value = true
        pass()

        assertEquals(asked, requests.toList())
        assertEquals(question, question<SyncSetupQuestion.BothHaveData>())
    }

    /** A bug in a part must not leave the screen at a look which has stopped. */
    @Test
    fun a_look_that_throws_is_tried_again() = setupTest {
        world.storeTeacherData()
        before = { if (it == "pull") error("a bug") }
        openApp(withSync = false)
        assertEquals(SyncSetupState.NotNow(SetupObstacle.TryLater), state)
        assertNull(ownerUid())

        before = {}
        pass(10.minutes)

        assertEquals("uid-1", ownerUid())
    }

    @Test
    fun it_goes_on_when_the_network_is_back() = Back.entries.forEach { back ->
        setupTest {
            noticesConnection = back == Back.Signal
            world.storeTeacherData()
            world.network.setOnline(false)
            openApp(withSync = false)
            // Long enough for the waits to reach their longest
            pass(30.minutes)
            assertEquals(offline, state, "$back")
            assertNull(ownerUid())

            world.network.setOnline(true)
            when (back) {
                Back.Signal -> pass(1.seconds)
                Back.Retry -> {
                    setup.retry()
                    pass(1.seconds)
                }
                Back.Visible -> {
                    isVisible.value = false
                    pass()
                    isVisible.value = true
                    pass()
                }
                Back.Wait -> pass(5.minutes)
            }

            assertEquals("uid-1", ownerUid(), "$back")
        }
    }
}
