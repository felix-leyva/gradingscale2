package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The border to #113: a class or a scale that is deleted on the server and needed here stays, with what belongs to it. */
class KeptParentTest {
    private val classK2 = key(SyncCollectionType.Classes, "k2")
    private val memberOfK2 = key(SyncCollectionType.ClassMembers, "k2", ADA)
    private val examOfK2 = key(SyncCollectionType.Evaluations, "e3")
    private val scale = SyncRowSamples.scale.key
    private val gradesOfScale = listOf(key(SyncCollectionType.Grades, "g1a"), key(SyncCollectionType.Grades, "g1b"))
    private val inUse = waits(ParkReason.IN_USE, 4)

    private fun PullTestDevice.deleteOnServer(vararg keys: RowKey) = account.batch { keys.forEach { delete(it, rev = 4) } }

    @Test
    fun a_class_with_an_evaluation_stays_with_its_members() = syncedTest {
        deleteOnServer(classK2, memberOfK2)
        val changed = changesOf { assertPull() }
        assertEquals(mapOf(parked(classK2) to inUse, parked(memberOfK2) to inUse, "cursor" to "${account.now}"), changed)
        assertEquals(setOf("classes IN_USE", "classMembers IN_USE"), reports.toSet())
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

        delete(examOfK2)
        val later = changesOf { assertPull() }
        val gone = listOf(row(classK2), row(memberOfK2), parked(classK2), parked(memberOfK2)).associateWith { GONE }
        val base = SyncRowSamples.all.first { it.key == classK2 }
        assertEquals(gone + mapOf(known(classK2) to dead(4, base), known(memberOfK2) to dead(4)), later)
    }

    @Test
    fun the_evaluation_that_goes_in_the_same_page_no_longer_counts() = syncedTest {
        deleteOnServer(classK2, memberOfK2, examOfK2)
        assertPull()
        listOf(classK2, memberOfK2, examOfK2).forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** The evaluation goes with its rubric and has no tombstone in this page: it must not keep the class or its member. */
    @Test
    fun a_class_goes_with_the_rubric_of_its_only_evaluation() = syncedTest {
        deleteOnServer(classK2, memberOfK2, SyncRowSamples.rubric.key)
        assertPull()
        listOf(classK2, memberOfK2, examOfK2, SyncRowSamples.rubric.key).forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
        assertEquals(emptyList(), reports)
    }

    /** An evaluation keeps its class, but it does not keep itself. */
    @Test
    fun one_of_two_evaluations_goes_and_the_class_stays() = syncedTest {
        val classK1 = key(SyncCollectionType.Classes, "k1")
        deleteOnServer(classK1, SyncRowSamples.evaluation.key)
        assertPull()
        assertFalse(row(SyncRowSamples.evaluation.key) in snapshot())
        assertEquals(inUse, snapshot()[parked(classK1)])
        assertTrue(row(classK1) in snapshot())
    }

    @Test
    fun a_member_of_a_class_that_is_not_deleted_goes() = syncedTest {
        deleteOnServer(key(SyncCollectionType.Classes, "k1"), memberOfK2)
        assertPull()
        assertFalse(row(memberOfK2) in snapshot())
    }

    @Test
    fun a_deleted_class_in_use_with_an_unsent_name_stays_unchanged() = syncedTest {
        edit(version(SyncRowSamples.all.first { it.key == classK2 }, 1))
        deleteOnServer(classK2)
        val changed = changesOf { assertPull() }
        assertEquals(mapOf(parked(classK2) to inUse, "cursor" to "${account.now}"), changed)
    }

    @Test
    fun a_scale_stays_with_its_grades_while_a_rubric_needs_them() = syncedTest {
        deleteOnServer(scale, *gradesOfScale.toTypedArray())
        val changed = changesOf { assertPull() }
        assertEquals((gradesOfScale + scale).associate { parked(it) to inUse } + ("cursor" to "${account.now}"), changed)

        // The deleting device copied the levels first; that version of the rubric arrives now.
        val copied = SyncRowSamples.rubric2.copy(deletedScaleLevels = persistentListOf(CustomLevel("g1a", "1+", 0.0)))
        account.put(SyncItem.Rubric(copied, sortKey = 1), rev = 4)
        assertPull()
        (gradesOfScale + scale).forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    @Test
    fun a_grade_of_a_scale_in_use_that_is_not_deleted_goes() = syncedTest {
        deleteOnServer(gradesOfScale.last())
        assertPull()
        assertFalse(row(gradesOfScale.last()) in snapshot())
    }

    @Test
    fun a_class_that_is_revived_without_one_member_loses_that_member() = syncedTest {
        deleteOnServer(classK2, memberOfK2)
        assertPull()
        val revived = SyncItem.SchoolClass("k2", "9c again", archived = false, sortKey = 12)
        account.put(revived, rev = 5)
        assertPull()
        assertEquals(alive(revived, 5), snapshot()[known(classK2)])
        assertFalse(row(memberOfK2) in snapshot())
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** #113 finds them by it: alive on the server, and neither stored nor parked here. */
    @Test
    fun rows_that_went_with_their_parent_stay_known_as_the_server_has_them() = syncedTest {
        val clean = key(SyncCollectionType.RosterRows, "e1", ADA)
        val unsent = SyncRowSamples.criterionGrade
        val inSamePage = SyncItem.CriterionGrade("e1", "ben", "c1a", "l1")
        edit(version(unsent, 1))
        account.batch {
            delete(SyncRowSamples.evaluation.key, rev = 4)
            put(inSamePage, rev = 4)
        }
        assertPull()
        val after = snapshot()
        listOf(clean, unsent.key, inSamePage.key).forEach { assertFalse(row(it) in after, "$it") }
        assertEquals(alive(SyncRowSamples.rosterRow, 3), after[known(clean)])
        assertEquals(alive(unsent, 3), after[known(unsent.key)])
        assertEquals(alive(inSamePage, 4), after[known(inSamePage.key)])
        assertEquals(discardedBy(SyncRowSamples.evaluation.key), after[entry(unsent.key)])
    }

    /** The evaluation moved off the rubric that is deleted in the same page. */
    @Test
    fun upserts_go_before_tombstones() = syncedTest {
        val moved = SyncItem.Evaluation("e3", "r2", "Term 2", "k2", sortKey = 13)
        account.batch {
            delete(SyncRowSamples.rubric.key, rev = 4)
            put(moved, rev = 4)
        }
        assertPull()
        assertFalse(row(SyncRowSamples.rubric.key) in snapshot())
        assertTrue(row(moved.key) in snapshot())
    }

    /** Both are read by the push: a held row is not sent, and neither are the children of a held tombstone. */
    @Test
    fun held_rows_and_tombstones_are_told_apart() = syncedTest {
        account.batch {
            delete(classK2, rev = 4)
            delete(key(SyncCollectionType.Grades, "g0a"), rev = 4)
            put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 1)
        }
        world.driver.failOn = "DELETE FROM grade "
        assertPull()
        assertEquals(setOf("classes~k2", "grades~g0a", "grades~g7a"), world.inStore { parkedRows.heldKeys() })
        assertEquals(setOf("classes~k2", "grades~g0a"), world.inStore { parkedRows.heldTombstoneKeys() })
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(key(SyncCollectionType.Grades, "g0a"))])
    }
}
