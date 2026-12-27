package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pull repeats the rows of the last 10 s, and an interrupted one starts again. */
class ApplyTwiceTest {
    /** One page with every line of the merge table and every reason to park. */
    private suspend fun PullTestDevice.everything() {
        edit(version(SyncRowSamples.criterionGrade, 1), version(SyncRowSamples.scale, 1))
        delete(SyncRowSamples.member.key, key(SyncCollectionType.Grades, "g0a"))
        val merged = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
        edit(version(merged, 1))
        val refusedRubric = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9"), sortKey = 1)
        account.batch {
            put(version(SyncRowSamples.schoolClass, 1), rev = 4)
            put(version(SyncRowSamples.scale, 2), rev = 4)
            put(version(SyncRowSamples.member, 2), rev = 4)
            delete(key(SyncCollectionType.Grades, "g0a"), rev = 4)
            delete(SyncRowSamples.criterionGrade.key, rev = 4)
            delete(key(SyncCollectionType.Evaluations, "e2"), rev = 4)
            delete(key(SyncCollectionType.Classes, "k2"), rev = 4)
            put(refusedRubric, rev = 1)
            put(merged.copy(rubric = merged.rubric.copy(subject = "There")), rev = 4)
            put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 1)
            put(version(SyncRowSamples.student, 1), rev = 4, schema = 2)
            putRaw("comments~1") { JsonObject(mapOf("updatedAt" to JsonPrimitive(it))) }
        }
    }

    @Test
    fun the_same_page_again_changes_nothing() = syncedTest {
        everything()
        assertPull()
        val before = world.driver.dump()
        assertEquals(5, before.getValue("sync_parked").size, "${before["sync_parked"]}")
        world.driver.writes.clear()

        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump(), "all tables, with their rowids")
        assertTrue(world.driver.writes.none { "sync_parked" in it || "INTO sync_row" in it })
        assertEquals(4, reports.size, "all but the class that is still in use: $reports")
    }

    @Test
    fun the_same_rows_from_the_start_change_nothing() = syncedTest {
        everything()
        assertPull()
        val before = snapshot()
        world.inStore { state.setCursor(0) }
        assertPull(isNews = false)
        assertEquals(before, snapshot())
    }

    @Test
    fun an_older_page_after_a_newer_one_leaves_the_cursor() = syncedTest {
        val cursor = world.inStore { state.read() }.cursor
        world.inStore { state.setCursor(cursor + 5_000) }
        val changed = changesOf { assertPull(isNews = false) }
        assertEquals(emptyMap(), changed, "the rows of the overlap are older than the cursor")
    }
}
