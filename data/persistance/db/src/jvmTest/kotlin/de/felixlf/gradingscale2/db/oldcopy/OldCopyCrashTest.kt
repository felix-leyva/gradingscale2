package de.felixlf.gradingscale2.db.oldcopy

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.restore.nextRev
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The app of a copy (#117) stops anywhere between the first look at the account and the last send: always with the same end. */
class OldCopyCrashTest {
    private class AppStopped : RuntimeException()

    private val exam = SyncRowSamples.evaluation
    private val scale = SyncRowSamples.scale
    private val facts = SyncRowSamples.criterionGrade
    private val style = key(SyncCollectionType.CriterionGrades, "e1", SyncRowSamples.ADA, "c2")
    private val gil = SyncItem.Student("gil", "Gil", sortKey = 90)

    /** Old changes that lose and that survive. Only the ack gives the copy away. */
    private suspend fun PullTestDevice.prepare() {
        edit(version(exam, 1), version(scale, 1), version(facts, 1), gil)
        delete(style)
        account.put(version(scale, 9), nextRev(scale.key))
        account.delete(facts.key, nextRev(facts.key))
        val ack = buildJsonObject {
            put("seq", 7)
            put("batch", "of-the-original")
            put("at", 1)
            put("epoch", 1)
        }
        account.server.write("users/${world.uid}/meta/acks/${world.deviceId}", ack)
    }

    private suspend fun PullTestDevice.assertEnd(rounds: CopyRounds, what: String) {
        rounds.sync(what)
        val rows = snapshot()
        listOf(version(exam, 1), gil, version(scale, 9)).forEach {
            assertEquals(ContentHash.of(it), rows[row(it.key)], "$what: ${it.key}")
        }
        listOf(facts.key, style).forEach { assertFalse(row(it) in rows, "$what: $it") }
        assertTrue(rounds.deviceId().startsWith("device-1-copy-"), what)
        assertEquals(emptyList(), notices(), what)
        assertEquals(null, world.inStore { state.read() }.resync, what)
        world.assertInSync(what)
    }

    private fun stopEverywhere(stopAt: suspend PullTestDevice.(rounds: CopyRounds, step: Int) -> Boolean): Int =
        generateSequence(0) { it + 1 }.takeWhile { step ->
            var wasStopped = false
            syncedTest {
                prepare()
                val rounds = CopyRounds(world, pageLimit = 8)
                wasStopped = stopAt(rounds, step)
                assertEnd(rounds, "stopped at $step")
            }
            wasStopped
        }.count()

    /** The first round finds the copy, the second one downloads and sends. */
    private suspend fun CopyRounds.runBoth(): RoundResult {
        run()
        return run()
    }

    @Test
    fun a_stop_around_any_request() {
        val steps = stopEverywhere { rounds, step ->
            var passed = 0
            val stopHere: suspend (String) -> Unit = { if (passed++ == step) throw AppStopped() }
            rounds.before = stopHere
            rounds.after = stopHere
            val wasStopped = try {
                assertEquals(RoundResult.Done, rounds.runBoth())
                false
            } catch (_: AppStopped) {
                true
            }
            rounds.before = {}
            rounds.after = {}
            wasStopped
        }
        assertTrue(steps > 20, "$steps")
    }

    @Test
    fun a_stop_at_any_write() {
        val steps = stopEverywhere { rounds, step ->
            world.driver.writesLeft = step
            val end = rounds.runBoth()
            world.driver.writesLeft = Int.MAX_VALUE
            end != RoundResult.Done
        }
        assertTrue(steps > 30, "$steps")
    }
}
