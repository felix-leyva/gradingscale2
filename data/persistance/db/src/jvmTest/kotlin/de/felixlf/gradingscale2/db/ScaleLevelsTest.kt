package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A scale that another device deleted leaves its levels in the rubrics that use it. Rubric r2 needs those of g1. */
class ScaleLevelsTest {
    private val scale = SyncRowSamples.scale.key
    private val grades = listOf(key(SyncCollectionType.Grades, "g1a"), key(SyncCollectionType.Grades, "g1b"))
    private val levels = persistentListOf(CustomLevel("g1a", "1+", 0.8099999999999999), CustomLevel("g1b", "2", 0.4))
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)

    private fun withLevels(item: SyncItem.Rubric) = item.copy(rubric = item.rubric.copy(deletedScaleLevels = levels))

    /** Another rubric like r2, with ids of its own. */
    private fun rubric(id: String, change: Rubric.() -> Rubric = { this }) = SyncItem.Rubric(
        SyncRowSamples.rubric2.copy(
            id = id,
            criteria = persistentListOf(Criterion("$id-1", "Voice", 1.0)),
            descriptors = persistentListOf(Descriptor(id, "$id-1", "g1a", "Clear")),
        ).change(),
        sortKey = 50,
    )

    private fun PullTestDevice.deleteScaleOnServer() = account.batch { (grades + scale).forEach { delete(it, rev = 4) } }

    private suspend fun PullTestDevice.damage(sql: String) = world.inStore { state.setCapture(false) }.also {
        world.driver.sql(sql)
        world.inStore { state.setCapture(true) }
    }

    @Test
    fun rubrics_without_a_copy_get_the_levels_and_are_sent() = syncedTest {
        val older = rubric("r0") { copy(deletedScaleLevels = persistentListOf(CustomLevel("old", "Old", 0.0))) }
        val second = rubric("r3")
        val ofOtherScale = rubric("r4") { copy(gradeScaleId = "g0", descriptors = persistentListOf()) }
        world.takeOver(listOf(older, ofOtherScale, second))
        deleteScaleOnServer()
        val changed = changesOf { assertPull() }
        val expected = (grades + scale).flatMap { listOf(row(it) to GONE, known(it) to dead(4)) } +
            listOf(talk, second).flatMap { listOf(row(it.key) to ContentHash.of(withLevels(it)), entry(it.key) to PENDING) } +
            ("cursor" to "${account.now}")
        assertEquals(expected.toMap(), changed, "the copy in r0 is newer than the scale here")
        assertEquals(emptyList(), reports)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    @Test
    fun an_unsent_edit_of_the_rubric_goes_along() = listOf(PENDING, "FAILED").forEach { status ->
        syncedTest {
            val edited = version(talk, 1) as SyncItem.Rubric
            edit(edited)
            if (status != PENDING) world.inStore { changes.settle(talk.key, SyncableStatus.FAILED, "REFUSED") }
            deleteScaleOnServer()
            assertPull()
            assertEquals(ContentHash.of(withLevels(edited)), snapshot()[row(talk.key)])
            assertEquals(PENDING, snapshot()[entry(talk.key)], status)
        }
    }

    /** The deleting device copied the levels first; its version of the rubric arrives in the same pull. */
    @Test
    fun a_copy_that_arrives_with_the_deletion_is_not_replaced() = syncedTest {
        val fromThere = talk.copy(rubric = talk.rubric.copy(deletedScaleLevels = persistentListOf(CustomLevel("g1a", "1", 0.0))))
        account.batch {
            put(fromThere, rev = 4)
            (grades + scale).forEach { delete(it, rev = 4) }
        }
        assertPull()
        assertEquals(ContentHash.of(fromThere), snapshot()[row(talk.key)])
        assertEquals(emptyList(), world.inStore { changes.pending() })
    }

    /** The copy was removed here, and the repair gives back what the server has: there is nothing to send. */
    @Test
    fun a_copy_the_server_has_already_is_not_sent() = syncedTest {
        account.put(withLevels(talk), rev = 4)
        assertPull()
        world.takeOver(listOf(talk))
        deleteScaleOnServer()
        assertPull()
        assertEquals(ContentHash.of(withLevels(talk)), snapshot()[row(talk.key)])
        assertEquals(emptyList(), world.driver.rows("SELECT * FROM syncable"))
    }

    /** The grades come pages before their scale, and are the levels that have to be copied. */
    @Test
    fun scale_and_grades_on_two_pages() = syncedTest {
        leaveOverlap()
        grades.forEach { account.delete(it, rev = 4) }
        account.put(SyncItem.Student("eve", "Eve", sortKey = 20), rev = 1)
        account.delete(scale, rev = 4)
        val afterFirstPage = pullInPages()
        assertEquals(waits(ParkReason.IN_USE, 4), afterFirstPage[parked(grades.first())])
        val after = snapshot()
        (grades + scale).forEach { assertFalse(row(it) in after, "$it") }
        assertEquals(ContentHash.of(withLevels(talk)), after[row(talk.key)])
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** One notice for the scale, and not one for each grade. */
    @Test
    fun an_unsent_grade_is_discarded_with_the_scale_as_the_cause() = syncedTest {
        edit(version(SyncRowSamples.grade, 1))
        deleteScaleOnServer()
        assertPull()
        assertEquals(discardedBy(scale), snapshot()[entry(SyncRowSamples.grade.key)])
        assertEquals(dead(4), snapshot()[known(SyncRowSamples.grade.key)])
    }

    @Test
    fun one_deleted_grade_of_a_scale_that_stays_goes() = syncedTest {
        account.delete(grades.last(), rev = 4)
        assertPull()
        assertFalse(row(grades.last()) in snapshot())
        assertFalse(entry(talk.key) in snapshot())
    }

    @Test
    fun a_scale_deleted_with_its_rubric_leaves_nothing() = syncedTest {
        val deleted = grades + scale + talk.key + SyncRowSamples.key(SyncCollectionType.Evaluations, "e2")
        account.batch { deleted.forEach { delete(it, rev = 4) } }
        assertPull()
        deleted.forEach { assertFalse(row(it) in snapshot(), "$it") }
        val collections = world.inStore { changes.pending() }.map { it.collection }.toSet()
        assertFalse(SyncCollectionType.Rubrics in collections, "only what is below the evaluation: $collections")
        assertFalse(SyncCollectionType.GradeScales in collections)
    }

    /**
     * The rubric was changed on another device before it was deleted there with its scale, and stays because e2 needs it (#407).
     * [kept] comes first, and the scale takes its levels from that version. Else a copy in the older version here would count as an
     * edit of the teacher, and be merged.
     */
    private fun staysWhileItsScaleGoes(kept: SyncItem.Rubric, expected: SyncItem.Rubric, vararg notices: String) = syncedTest {
        account.batch {
            (grades + scale).forEach { delete(it, rev = 4) }
            delete(talk.key, rev = 5, kept = kept)
        }
        assertPull()
        assertEquals(ContentHash.of(expected), snapshot()[row(talk.key)])
        assertEquals(notices.toList(), notices())
        assertEquals(dead(5, kept), snapshot()[known(talk.key)])
        assertEquals(listOf(talk.key), world.inStore { changes.pending() })
    }

    @Test
    fun a_rubric_that_stays_gets_the_levels_into_the_version_that_was_deleted() {
        val changed = talk.copy(
            rubric = talk.rubric.copy(
                name = "Talk 2",
                criteria = persistentListOf(Criterion("d1", "Voice", 0.5), Criterion("d2", "Eyes", 0.5)),
                descriptors = talk.rubric.descriptors.add(Descriptor("r2", "d2", "g1b", "Often")),
            ),
        )
        staysWhileItsScaleGoes(
            kept = changed,
            expected = withLevels(changed),
            "scale gone rubrics~r2 (Talk 2), locked: true",
            "scale gone rubrics~r1 (Essay), locked: false",
            "back rubrics~r2 (Talk 2, Talk), deleted: ELSEWHERE",
        )
    }

    @Test
    fun a_rubric_that_stays_gets_no_levels_of_a_scale_that_the_deleted_version_had_left() {
        val moved = talk.copy(rubric = talk.rubric.copy(gradeScaleId = "g0", descriptors = persistentListOf()))
        staysWhileItsScaleGoes(
            kept = moved,
            expected = moved,
            "scale gone rubrics~r1 (Essay), locked: false",
            "back rubrics~r2 (Talk, Talk), deleted: ELSEWHERE",
            "levels rubrics~r2 (Talk): 1",
        )
    }

    /** As in the app: nothing can be copied, so the deletion goes on. */
    @Test
    fun what_cannot_be_read_does_not_stop_the_deletion() = listOf(
        "UPDATE criterion SET weight = 0.5 WHERE id = 'd1'",
        "UPDATE grade_scale SET total_points = 0.0 WHERE id = 'g1'",
        // Texts of an older scale with the same id.
        "UPDATE descriptor SET level_key = 'old' WHERE rubric_id = 'r2'",
    ).forEach { damage ->
        syncedTest {
            damage(damage)
            val rubricBefore = snapshot()[row(talk.key)]
            deleteScaleOnServer()
            assertPull()
            val after = snapshot()
            (grades + scale).forEach { assertFalse(row(it) in after, "$it: $damage") }
            assertEquals(rubricBefore, after[row(talk.key)], damage)
            assertFalse(entry(talk.key) in after, damage)
            assertEquals(emptyList(), world.inStore { parkedRows.all() })
        }
    }

    /** With the scale its grades wait too, or there would be no levels left to copy. */
    @Test
    fun a_refused_copy_keeps_the_scale_for_the_next_pull() = syncedTest {
        val second = rubric("r3")
        world.takeOver(listOf(second))
        deleteScaleOnServer()
        world.driver.onWrite = { _, sql -> if (sql.startsWith("INSERT INTO sync_mark")) error("disk full") }
        val changed = changesOf { assertPull() }
        val expected = grades.associate { parked(it) to waits(ParkReason.IN_USE, 4) } +
            mapOf(parked(scale) to waits(ParkReason.REFUSED, 4), "cursor" to "${account.now}")
        assertEquals(expected, changed, "the copy that was written before is undone")
        assertEquals(listOf("gradeScales REFUSED"), reports)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

        world.driver.onWrite = { _, _ -> }
        assertPull()
        val after = snapshot()
        (grades + scale).forEach { assertFalse(row(it) in after, "$it") }
        listOf(talk, second).forEach { assertEquals(ContentHash.of(withLevels(it)), after[row(it.key)]) }
        assertTrue(after.keys.none { it.startsWith("parked") })
    }
}
