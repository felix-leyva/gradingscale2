package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/**
 * The teacher deleted a scale and brought it back under its old ids (#328), and then the account is restored. Rubric r2 takes
 * its levels from the scale: it has a copy of them exactly while the scale is gone.
 */
class ScaleBroughtBackTest {
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val scaleKeys = withChildren(SyncRowSamples.scale.key)

    private suspend fun PullTestDevice.storedScale(): GradeScale? = world.scaleDao.getGradeScales().first().find { it.id == "g1" }

    private suspend fun PullTestDevice.storedTalk(): Rubric = world.daos.rubricDao.getRubrics().first().first { it.id == "r2" }

    /** The scale is gone on both sides, and r2 has the copy that is returned. */
    private suspend fun PullTestDevice.deletedScale(): GradeScale {
        val scale = assertNotNull(storedScale())
        delete(SyncRowSamples.scale.key)
        edit(talk.withCopyOf(scale))
        assertRound()
        assertFalse(isAliveOnServer(SyncRowSamples.scale.key))
        return scale
    }

    private fun SyncItem.Rubric.withCopyOf(scale: GradeScale) =
        copy(rubric = rubric.copy(deletedScaleLevels = Levels.copyOf(scale)))

    private suspend fun PullTestDevice.bringBack(scale: GradeScale) =
        assertEquals(RestoreGradeScaleResult.Restored, world.scaleDao.restoreGradeScale(scale))

    private suspend fun PullTestDevice.assertScaleIsBack(scale: GradeScale) {
        assertEquals(scale, storedScale())
        assertEquals(talk.rubric, storedTalk(), "without a copy")
        assertEquals(emptyList(), arrivals)
        assertEquals(emptyList(), notices())
        world.assertInSync()
    }

    @Test
    fun it_stays_if_the_backup_knows_it_as_deleted() = syncedTest {
        val scale = deletedScale()
        bringBack(scale)
        restore(changed = listOf(talk.withCopyOf(scale)), deleted = scaleKeys.toList())

        assertRound()

        assertScaleIsBack(scale)
    }

    @Test
    fun it_stays_if_the_backup_is_older_than_the_deletion() = syncedTest {
        val scale = deletedScale()
        bringBack(scale)
        restore()

        assertRound()

        assertScaleIsBack(scale)
    }

    @Test
    fun it_stays_if_the_account_does_not_know_it() = syncedTest {
        val scale = deletedScale()
        bringBack(scale)
        restore(changed = listOf(talk.withCopyOf(scale)))
        forgetOnServer(scaleKeys)

        assertRound()

        assertScaleIsBack(scale)
    }

    /** The server had it alive, so its tombstone is news. The rubric gets its copy again, as after any deletion. */
    @Test
    fun it_goes_if_it_was_sent_before_and_the_backup_knows_it_as_deleted() = syncedTest {
        val scale = deletedScale()
        bringBack(scale)
        assertRound()
        restore(changed = listOf(talk.withCopyOf(scale)), deleted = scaleKeys.toList())

        assertRound()

        scaleKeys.forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertEquals(talk.withCopyOf(scale).rubric, storedTalk())
        assertEquals(listOf(RubricArrival("r2", "laptop")), arrivals)
        world.assertInSync()
    }
}
