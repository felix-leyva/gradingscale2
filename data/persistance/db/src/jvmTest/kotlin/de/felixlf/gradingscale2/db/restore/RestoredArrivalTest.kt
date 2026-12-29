package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a complete download reports to the screens that are open (#122): only the rubrics whose content it changes. */
class RestoredArrivalTest {
    private val essay = SyncRowSamples.rubric
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)

    private fun SyncItem.Rubric.named(name: String) = copy(rubric = rubric.copy(name = name))

    /** Every row comes again. With small pages the rubrics are not on the last one. */
    @Test
    fun only_a_rubric_that_the_restore_put_back_is_reported_and_once() = listOf(8, Int.MAX_VALUE).forEach { limit ->
        syncedTest {
            restore(changed = listOf(essay.named("Before")))
            val transport = PullTransport(world.transport, limit)

            round(transport)
            assertRound()

            assertTrue(limit > 8 || transport.pulls.size > 2, "one page only")
            assertEquals(listOf(RubricArrival("r1", "laptop")), arrivals)
            world.assertInSync()
        }
    }

    /** The clean one is removed with the last page, and the changed one is sent again. */
    @Test
    fun missing_rubrics_are_not_reported() = syncedTest {
        restore()
        forgetOnServer(withChildren(essay.key) + withChildren(talk.key))
        edit(talk.named("Here"))

        assertRound()

        assertFalse(row(essay.key) in snapshot())
        assertEquals(ContentHash.of(talk.named("Here")), snapshot()[row(talk.key)])
        assertTrue(isAliveOnServer(talk.key))
        assertEquals(emptyList(), arrivals)
        world.assertInSync()
    }

    /** It changes on the last page and by no device; r1 has levels of its own. */
    @Test
    fun a_rubric_that_keeps_the_levels_of_a_missing_scale_is_reported() = syncedTest {
        restore()
        forgetOnServer(withChildren(SyncRowSamples.scale.key))

        assertRound()

        assertFalse(row(SyncRowSamples.scale.key) in snapshot())
        assertEquals(listOf(RubricArrival("r2", "restore")), arrivals)
        world.assertInSync()
    }

    @Test
    fun an_empty_account_reports_nothing() = syncedTest {
        restore()
        forgetOnServer(SyncRowSamples.all.map { it.key })
        account.setLastWrite(null)

        assertRound()

        assertEquals(emptyList(), arrivals)
        assertTrue(isAliveOnServer(essay.key))
        world.assertInSync()
    }
}
