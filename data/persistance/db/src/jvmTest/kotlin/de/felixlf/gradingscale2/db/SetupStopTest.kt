package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * A take-over is whole or not at all, and a killed app goes on where it was: stopped at every write of the database and
 * before and after every request, no data is lost and nothing of one account reaches another.
 */
class SetupStopTest {
    @Test
    fun a_stop_at_any_write_of_an_answered_take_over_leaves_everything_as_it_was() =
        listOf(SetupFlow.Combine, SetupFlow.UseAccount, SetupFlow.Replace).forEach { flow ->
            setupTest {
                flow.prepare(this)
                openApp(withSync = false)
                val question = question<SyncSetupQuestion>()
                val give = checkNotNull(flow.answer(question))
                val before = dump()
                var writes = 0
                while (ownerUid() != flow.owner) {
                    world.driver.writesLeft = writes++
                    answer(give)
                    pass()
                    world.driver.writesLeft = Int.MAX_VALUE
                    if (ownerUid() != flow.owner) assertEquals(before, dump(), "$flow stopped after ${writes - 1} writes")
                    assertTrue(writes < 500, "$flow never finishes")
                }
                assertTrue(writes > 5, "$flow has only $writes writes")
                killApp()
                openApp()
                settle()
                assertEquals(flow.students, names("student"), "$flow")
                assertInSync(flow.owner, "$flow")
            }
        }

    @Test
    fun a_stop_at_any_write_of_a_take_over_without_a_question_leaves_everything_as_it_was() =
        listOf(SetupFlow.Download, SetupFlow.Upload).forEach { flow ->
            setupTest {
                flow.prepare(this)
                val before = dump()
                var writes = 0
                while (ownerUid() == null) {
                    world.driver.writesLeft = writes++
                    openApp(withSync = false)
                    pass()
                    killApp()
                    world.driver.writesLeft = Int.MAX_VALUE
                    if (ownerUid() == null) assertEquals(before, dump(), "$flow stopped after ${writes - 1} writes")
                    assertTrue(writes < 500, "$flow never finishes")
                }
                openApp()
                settle()
                assertEquals(flow.students, names("student"), "$flow")
                assertInSync(flow.owner, "$flow")
            }
        }

    @Test
    fun a_download_that_was_taken_over_goes_on_after_a_stop() = stopAtEveryRequest(SetupFlow.Download)

    @Test
    fun an_upload_to_a_new_account_goes_on_after_a_stop() = stopAtEveryRequest(SetupFlow.Upload)

    @Test
    fun a_combination_goes_on_after_a_stop() = stopAtEveryRequest(SetupFlow.Combine)

    @Test
    fun using_the_account_goes_on_after_a_stop() = stopAtEveryRequest(SetupFlow.UseAccount)

    @Test
    fun replacing_goes_on_after_a_stop() = stopAtEveryRequest(SetupFlow.Replace)

    private fun stopAtEveryRequest(flow: SetupFlow) {
        var requestsOfAWholeRun = 0
        setupTest { requestsOfAWholeRun = run(flow, stopAt = -1, isAfter = false) }
        assertTrue(requestsOfAWholeRun > 5, "$flow made $requestsOfAWholeRun requests")
        repeat(requestsOfAWholeRun) { request ->
            setupTest { run(flow, request, isAfter = false) }
            setupTest { run(flow, request, isAfter = true) }
        }
    }

    /** Runs [flow] to its end, killing the app once at the request [stopAt]. Returns the number of requests. */
    private suspend fun SetupDevice.run(flow: SetupFlow, stopAt: Int, isAfter: Boolean): Int {
        val oldAccount: JsonElement? = flow.prepare(this)
        var count = 0
        var isStopped = false
        requests.clear()
        val stop: suspend (String) -> Unit = {
            if (!isStopped && count++ == stopAt) {
                isStopped = true
                dieHere()
            }
        }
        if (isAfter) after = stop else before = stop
        finish(flow, "$flow stopped ${if (isAfter) "after" else "before"} request $stopAt")

        assertEquals(stopAt >= 0, isStopped, "$flow never came to request $stopAt")
        assertEquals(flow.students, names("student"), "$flow $stopAt")
        assertInSync(flow.owner, "$flow $stopAt $isAfter")
        oldAccount?.let { assertEquals(it, serverData("uid-1"), "$flow $stopAt: the old account was written to") }
        return requests.size
    }

    private suspend fun SetupDevice.finish(flow: SetupFlow, what: String) {
        var isAnswered = false
        openApp()
        repeat(100) {
            if (!isRunning) {
                openApp()
                isAnswered = false
            }
            val current = state
            if (current is SyncSetupState.Asks && !isAnswered) {
                flow.answer(current.question)?.let {
                    answer(it)
                    isAnswered = true
                }
            }
            if (current == SyncSetupState.Done && ownerUid() == flow.owner) return settle()
            pass()
        }
        fail("$what did not finish: $state, owner ${ownerUid()}")
    }
}
