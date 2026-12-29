package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Whatever write or request a deletion stops or fails at, a teacher who follows the offers gets it done, and nothing else goes.
 * The teacher shares two items; with "stop sharing" none stays, without it both do, and nobody else's are touched. Either way
 * the teacher's sharer code is retired before the login goes.
 */
class StopAndContinueTest {
    private val proof = SignInProof.Password("secret")

    @Test
    fun `stopped or failed anywhere, it can be finished on the same device`() = everyInterruption { device, removes, stops ->
        finishAsTeacher(device, removes, stops)

        assertNull(device.record)
        assertNull(device.localData.syncedUid)
        assertEquals(if (removes) 0 else 3, device.localData.classes)
        assertTrue(device.scales.builtInScalesCreated)
    }

    @Test
    fun `stopped or failed anywhere, it can be finished on another device without a record`() =
        everyInterruption { device, removes, stops ->
            val laptop = DeletionDevice(device.online)

            finishAsTeacher(laptop, removes, stops)

            assertNull(laptop.record)
            // The first device lost its login. Its record waits for the teacher, and nothing there was removed unasked.
            if (device.record != null && device.localData.removedFor == null) assertEquals(3, device.localData.classes)
        }

    private fun everyInterruption(continueOn: suspend (DeletionDevice, removes: Boolean, stops: Boolean) -> Unit) = runTest {
        listOf(false to false, false to true, true to false, true to true).forEach { (removes, stops) ->
            Interruption.Kind.entries.forEach { kind ->
                var at = 0
                do {
                    val device = DeletionDevice(worldWithShares())
                    val interruption = Interruption(at++, kind)
                    untilStopped { device.deleteAndFinish(device.start(interruption), removes, stops) }

                    val hasLogin = TEACHER in device.online.logins
                    assertTrue(hasLogin || !device.online.hasData(TEACHER), "nobody could remove the data any more")
                    assertTrue(hasLogin || !stops || device.online.linesOf(TEACHER).isEmpty(), "nobody could stop sharing any more")
                    assertTrue(hasLogin || TEACHER in device.online.retiredSharers, "nobody could retire the code any more")

                    continueOn(device, removes, stops)

                    val case = "$kind at ${at - 1}, removes=$removes, stops=$stops"
                    assertFalse(device.online.hasData(TEACHER), case)
                    assertFalse(TEACHER in device.online.logins, case)
                    assertTrue(device.online.isMarked(TEACHER), case)
                    assertEquals(setOf(TEACHER), device.online.retiredSharers, case)
                    assertEquals(if (stops) emptySet() else setOf(shareId(1), shareId(2)), device.online.linesOf(TEACHER), case)
                    assertEquals(setOf(shareId(3)), device.online.linesOf(OTHER), case)
                    assertEquals(setOf(shareId(4)), device.online.linesOf(ANONYMOUS), case)
                    assertTrue(device.online.hasData(OTHER) && OTHER in device.online.logins, case)
                } while (interruption.hasHappened)
                assertTrue(at > 10, "only $at steps")
            }
        }
    }

    private fun worldWithShares() = OnlineWorld().apply {
        share(TEACHER, 1, 2)
        share(OTHER, 3)
        share(ANONYMOUS, 4)
    }

    /** What the box would send: ticked for what the teacher shares just now, or unticked. */
    private fun DeletionDevice.choice(stops: Boolean): SharesChoice =
        if (stops) SharesChoice.Stop(online.linesOf(TEACHER).toImmutableSet()) else SharesChoice.Keep

    private suspend fun untilStopped(block: suspend () -> Unit) = try {
        block()
    } catch (_: AppStopped) {
        // The next start has to cope.
    }

    private suspend fun DeletionDevice.deleteAndFinish(app: DeletionDevice.App, removes: Boolean, stops: Boolean) {
        app.delete(removes, choice(stops), proof).onRight { app.finish(removes) }
    }

    /** A new start for every tap, as slow as a teacher can be. Signs in again whenever that is possible. */
    private suspend fun finishAsTeacher(device: DeletionDevice, removes: Boolean, stops: Boolean) {
        repeat(MOST_TAPS) {
            val app = device.start()
            app.resume()
            when (val offer = app.unfinished()) {
                is UnfinishedDeletion.Account -> {
                    // Past the online part there is no box, and the stored choice is what is sent.
                    val choice = offer.shares?.takeUnless { offer.isSharesOpen } ?: device.choice(stops)
                    app.delete(removes, choice, null).onRight { app.finish(removes) }
                }
                is UnfinishedDeletion.LocalData -> app.finish(removes)
                is UnfinishedDeletion.SignInLost ->
                    if (TEACHER in device.online.logins) device.signIn.uid = TEACHER else app.confirmGone()
                null -> when {
                    TEACHER !in device.online.logins -> return
                    device.signIn.uid == null -> device.signIn.uid = TEACHER
                    else -> device.deleteAndFinish(app, removes, stops)
                }
            }
        }
        error("not finished after $MOST_TAPS taps: ${device.record}, ${device.calls}")
    }

    private companion object {
        const val MOST_TAPS = 6
        const val ANONYMOUS = "anonymous-session"
    }
}
