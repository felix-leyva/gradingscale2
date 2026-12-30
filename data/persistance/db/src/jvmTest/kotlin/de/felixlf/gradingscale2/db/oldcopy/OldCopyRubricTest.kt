package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.Some
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.restore.nextRev
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A rubric is merged, so its old changes and those of today have to be told apart within one row (#117). */
class OldCopyRubricTest {
    private val base = SyncRowSamples.rubric

    private fun copyTest(block: suspend PullTestDevice.(CopyRounds) -> Unit) = syncedTest {
        world.installation = Some("another phone")
        block(CopyRounds(world))
    }

    private fun SyncItem.Rubric.with(change: Rubric.() -> Rubric) = copy(rubric = rubric.change())

    private suspend fun PullTestDevice.stored(): SyncItem.Rubric =
        assertIs(assertIs<LocalRow.Present>(world.inStore { localRows.read(base.key) }).item)

    private suspend fun PullTestDevice.change(change: Rubric.() -> Rubric) = edit(stored().with(change))

    private fun PullTestDevice.serverHas(change: Rubric.() -> Rubric) = account.put(base.with(change), nextRev(base.key))

    private suspend fun PullTestDevice.assertParts(name: String, subject: String, firstCriterion: String) = with(stored().rubric) {
        assertEquals(listOf(name, subject, firstCriterion), listOf(this.name, this.subject, criteria.first().name))
    }

    private fun Rubric.withFirstCriterion(name: String): Rubric = copy(criteria = criteria.set(0, criteria.first().copy(name = name)))

    @Test
    fun only_what_was_changed_after_the_detection_wins_over_the_server() = copyTest { rounds ->
        change { copy(name = "Old") }
        rounds.findOut()
        change { copy(subject = "New") }
        serverHas { copy(name = "Server").withFirstCriterion("Server") }

        rounds.sync()

        assertParts("Server", "New", "Server")
        world.assertInSync()
    }

    /** A value that the first merge took from the server is no change of this device. */
    @Test
    fun the_content_of_the_detection_is_the_base_of_one_merge_only() = copyTest { rounds ->
        change { copy(name = "Old") }
        rounds.findOut()
        change { copy(subject = "New") }
        serverHas { copy(name = "Server 1") }
        assertPull()
        assertParts("Server 1", "New", base.rubric.criteria.first().name)
        assertEquals("PENDING", snapshot()[entry(base.key)])

        serverHas { copy(name = "Server 2") }
        rounds.sync()

        assertParts("Server 2", "New", base.rubric.criteria.first().name)
        world.assertInSync()
    }

    @Test
    fun a_merge_that_sqlite_refuses_keeps_the_old_entry_for_the_next_one() = copyTest { rounds ->
        change { copy(name = "Old") }
        rounds.findOut()
        change { copy(subject = "New") }
        serverHas { copy(name = "Server") }
        val before = assertNotNull(world.inStore { changes.oldCopy(base.key) }?.base)
        world.driver.sql("CREATE TRIGGER refuse BEFORE UPDATE ON rubric BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        rounds.run()
        world.driver.sql("DROP TRIGGER refuse")
        assertEquals(before, world.inStore { changes.oldCopy(base.key) }?.base)
        assertParts("Old", "New", base.rubric.criteria.first().name)
        assertEquals(emptyList(), rounds.sent.toList())

        rounds.sync()

        assertParts("Server", "New", base.rubric.criteria.first().name)
        world.assertInSync()
    }

    /** The server has what the change was made on, so there is nothing to merge, and later versions are merged on that. */
    @Test
    fun over_the_own_version_that_landed_nothing_is_merged() = copyTest { rounds ->
        change { copy(name = "Landed") }
        rounds.after = { if (it == PUSH) world.network.setOnline(false) }
        rounds.run()
        rounds.after = {}
        world.network.setOnline(true)
        rounds.findOut()
        change { copy(subject = "New") }

        assertPull()

        assertParts("Landed", "New", base.rubric.criteria.first().name)
        assertEquals("PENDING", snapshot()[entry(base.key)])
        assertEquals(emptyList(), notices())
        serverHas { copy(name = "Landed").withFirstCriterion("Server") }
        rounds.sync()
        assertParts("Landed", "New", "Server")
        world.assertInSync()
    }

    /** The grade hangs on a criterion that only the old version has. Sent alone, no other device could store it. */
    @Test
    fun a_grade_on_a_criterion_of_the_old_change_shares_its_fate() = listOf(false, true).forEach { isServerNewer ->
        copyTest { rounds ->
            val added = SyncItem.CriterionGrade("e1", ADA, "c3", "l1", exactPercent = 0.8)
            val first = base.rubric.criteria.first()
            val withThree = persistentListOf(first, Criterion("c2", "Style", 0.2), Criterion("c3", "Added", 0.2))
            change { copy(criteria = withThree) }
            edit(added)
            rounds.findOut()
            if (isServerNewer) serverHas { copy(name = "Server") }

            rounds.sync("$isServerNewer")

            assertEquals(isServerNewer, rounds.sent.none { "c3" in it.body }, "$isServerNewer")
            val bodies = rounds.sent.filter { "criterionGrades~e1" in it.body && "c3" in it.body }
            assertTrue(bodies.all { "rubrics~r1" in it.body }, "the rubric comes with it")
            world.assertGradesHaveTheirCriterion()
        }
    }

    /** The rubric waits, because its newer version on the server cannot be taken over. The grade of today has to wait with it. */
    @Test
    fun a_new_grade_waits_for_a_rubric_whose_old_change_is_still_undecided() = copyTest { rounds ->
        val withThree = persistentListOf(base.rubric.criteria.first(), Criterion("c2", "Style", 0.2), Criterion("c3", "Added", 0.2))
        change { copy(criteria = withThree) }
        rounds.findOut()
        edit(SyncItem.CriterionGrade("e1", ADA, "c3", "l1", exactPercent = 0.8))
        serverHas { copy(name = "Server") }
        world.driver.sql("CREATE TRIGGER refuse BEFORE UPDATE ON rubric BEGIN SELECT RAISE(ABORT, 'disk full'); END")

        rounds.run()

        assertEquals("OLD_COPY", snapshot()[entry(base.key)])
        assertEquals(emptyList(), rounds.sent.toList())
    }

    private suspend fun SyncWorld.assertGradesHaveTheirCriterion() {
        assertEquals(0, daos.foreignKeyViolations())
        assertEquals(emptyList(), inStore { changes.ofOldCopy() })
    }
}
