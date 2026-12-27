package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whatever write or request a deletion stops or fails at, a teacher who follows the offers gets it done, and nothing else goes. */
class StopAndContinueTest {
    private val proof = SignInProof.Password("secret")

    @Test
    fun `stopped or failed anywhere, it can be finished on the same device`() = everyInterruption { device, removes ->
        finishAsTeacher(device, removes)

        assertNull(device.record)
        assertNull(device.localData.syncedUid)
        assertEquals(if (removes) 0 else 3, device.localData.classes)
        assertTrue(device.scales.builtInScalesCreated)
    }

    @Test
    fun `stopped or failed anywhere, it can be finished on another device without a record`() = everyInterruption { device, removes ->
        val laptop = DeletionDevice(device.online)

        finishAsTeacher(laptop, removes)

        assertNull(laptop.record)
        // The first device lost its login. Its record waits for the teacher, and nothing there was removed unasked.
        if (device.record != null && device.localData.removedFor == null) assertEquals(3, device.localData.classes)
    }

    private fun everyInterruption(continueOn: suspend (DeletionDevice, removes: Boolean) -> Unit) = runTest {
        listOf(false, true).forEach { removes ->
            Interruption.Kind.entries.forEach { kind ->
                var at = 0
                do {
                    val device = DeletionDevice(OnlineWorld())
                    val interruption = Interruption(at++, kind)
                    untilStopped { deleteAndFinish(device.start(interruption), removes) }

                    val hasLogin = TEACHER in device.online.logins
                    assertTrue(hasLogin || !device.online.hasData(TEACHER), "nobody could remove the data any more")

                    continueOn(device, removes)

                    val case = "$kind at ${at - 1}, removes=$removes"
                    assertFalse(device.online.hasData(TEACHER), case)
                    assertFalse(TEACHER in device.online.logins, case)
                    assertTrue(device.online.isMarked(TEACHER), case)
                    assertTrue(device.online.hasData(OTHER) && OTHER in device.online.logins, case)
                } while (interruption.hasHappened)
                assertTrue(at > 10, "only $at steps")
            }
        }
    }

    private suspend fun untilStopped(block: suspend () -> Unit) = try {
        block()
    } catch (_: AppStopped) {
        // The next start has to cope.
    }

    private suspend fun deleteAndFinish(app: DeletionDevice.App, removes: Boolean) {
        app.delete(removes, proof).onRight { app.finish(removes) }
    }

    /** A new start for every tap, as slow as a teacher can be. Signs in again whenever that is possible. */
    private suspend fun finishAsTeacher(device: DeletionDevice, removes: Boolean) {
        repeat(MOST_TAPS) {
            val app = device.start()
            app.resume()
            when (app.unfinished()) {
                is UnfinishedDeletion.Account -> app.delete(removes, null).onRight { app.finish(removes) }
                is UnfinishedDeletion.LocalData -> app.finish(removes)
                is UnfinishedDeletion.SignInLost ->
                    if (TEACHER in device.online.logins) device.signIn.uid = TEACHER else app.confirmGone()
                null -> when {
                    TEACHER !in device.online.logins -> return
                    device.signIn.uid == null -> device.signIn.uid = TEACHER
                    else -> deleteAndFinish(app, removes)
                }
            }
        }
        error("not finished after $MOST_TAPS taps: ${device.record}, ${device.calls}")
    }

    private companion object {
        const val MOST_TAPS = 6
    }
}
