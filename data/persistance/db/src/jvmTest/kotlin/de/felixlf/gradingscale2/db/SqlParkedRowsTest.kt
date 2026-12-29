package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SqlParkedRowsTest {
    private val alive = """{"c":"students","rev":4,"deletedAt":null,"v":{"name":"Zoë 'O'"}}"""
    private val tombstone = """{"c":"classes","rev":4,"deletedAt":1782500000000}"""

    private fun parked(
        rowKey: String,
        rev: Long? = 4,
        source: String = alive,
        reason: ParkReason = ParkReason.REFUSED,
        appVersion: String = "7",
    ) = ParkedRow(rowKey, rev, source, reason, appVersion)

    private fun fields(row: ParkedRow) = listOf(row.rowKey, row.rev, row.source, row.reason, row.appVersion)

    private suspend fun SyncWorld.park(vararg rows: ParkedRow) = inStore { rows.forEach { parkedRows.park(it) } }

    private suspend fun SyncWorld.assertParked(vararg expected: ParkedRow) =
        assertEquals(expected.map(::fields), inStore { parkedRows.all() }.map(::fields))

    @Test
    fun a_row_is_kept_whole_and_all_come_in_a_fixed_order() = syncTest {
        val rows = (ParkReason.entries - ParkReason.LOST_CRITERION).map { parked("$it", reason = it) }
        park(*rows.toTypedArray())
        assertParked(*rows.sortedBy { it.rowKey }.toTypedArray())
    }

    @Test
    fun a_row_without_a_readable_revision_has_none_when_it_is_read() = syncTest {
        park(parked("a", rev = 1), parked("b", rev = null), parked("c", rev = Long.MAX_VALUE))
        assertParked(parked("a", rev = 1), parked("b", rev = null), parked("c", rev = Long.MAX_VALUE))
        assertEquals("0", driver.value("SELECT rev FROM sync_parked WHERE row_key = 'b'"))
    }

    @Test
    fun a_local_grade_is_no_server_row() = syncTest {
        driver.sql("INSERT INTO sync_parked VALUES ('a', 0, '{}', 'LOST_CRITERION', '7')")
        park(parked("b"))
        assertParked(parked("b"))
    }

    /** Before a complete download, which brings all rows of the server again, but not a grade that was set aside here. */
    @Test
    fun all_server_rows_go_at_once_and_a_local_grade_stays() = syncTest {
        driver.sql("INSERT INTO sync_parked VALUES ('lost:a', 0, '{}', 'LOST_CRITERION', '7')")
        park(*(ParkReason.entries - ParkReason.LOST_CRITERION).map { parked("$it", reason = it) }.toTypedArray())

        inStore { parkedRows.removeAll() }

        assertParked()
        assertEquals("lost:a", driver.value("SELECT group_concat(row_key) FROM sync_parked"))
    }

    @Test
    fun another_version_of_a_row_replaces_its_entry() = syncTest {
        val before = parked("b")
        listOf(
            parked("b", rev = 5),
            parked("b", rev = null),
            parked("b", source = tombstone),
            parked("b", reason = ParkReason.IN_USE),
            parked("b", appVersion = "8"),
        ).forEach { after ->
            park(parked("a"), before, after)
            assertParked(parked("a"), after)
        }
    }

    @Test
    fun the_same_row_again_writes_nothing() = syncTest {
        park(parked("a"), parked("b", rev = null))
        val before = driver.dump()
        driver.writes.clear()
        park(parked("a"), parked("b", rev = null))
        assertEquals(before, driver.dump())
        assertFalse(driver.writes.any { "sync_parked" in it }, "${driver.writes}")
    }

    @Test
    fun only_the_named_row_is_removed() = syncTest {
        park(parked("a"), parked("b"), parked("c"))
        inStore {
            parkedRows.remove("b")
            parkedRows.remove("unknown")
        }
        assertParked(parked("a"), parked("c"))
    }

    /** The push reads these two. A child of a held tombstone waits, a child of a held upsert does not. */
    @Test
    fun a_parked_row_is_held_and_a_tombstone_known_as_one() = syncTest {
        park(
            parked("students~a"),
            parked("classes~k1", source = tombstone, reason = ParkReason.IN_USE),
            parked("students~b", source = tombstone, reason = ParkReason.REFUSED),
            parked("students~c", source = alive, reason = ParkReason.MISSING_PARENT),
        )
        suspend fun held() = inStore { parkedRows.heldKeys() to parkedRows.heldTombstoneKeys() }
        assertEquals(setOf("students~a", "classes~k1", "students~b", "students~c") to setOf("classes~k1", "students~b"), held())

        park(parked("students~b", rev = 5, source = alive))
        inStore { parkedRows.remove("classes~k1") }
        assertEquals(setOf("students~a", "students~b", "students~c") to emptySet<String>(), held(), "revived, and applied")
    }
}
