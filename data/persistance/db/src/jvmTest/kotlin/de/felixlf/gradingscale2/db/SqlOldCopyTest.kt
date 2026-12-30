package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The unsent changes of an old copy (#117) in `syncable`. */
class SqlOldCopyTest {
    private val ana = student("ana")
    private val ben = student("ben")
    private val cem = student("cem")
    private val dana = student("dana")
    private val rubric = RowKey(SyncCollectionType.Rubrics, persistentListOf("r1"))
    private val batch = FrozenBatch(id = "b1", seq = 4, body = "{}")

    private fun student(id: String) = RowKey(SyncCollectionType.Students, persistentListOf(id))

    private suspend fun SyncWorld.mark(vararg keys: RowKey) = inStore { keys.forEach { changes.mark(it) } }

    /** `k1 status sent_rev sent_hash`, in the order of the entries. */
    private suspend fun SyncWorld.entries(): List<String> = driver.rows("SELECT * FROM syncable ORDER BY id")
        .map { row -> listOf("k1", "status", "sent_rev", "sent_hash").map { row[it] }.joinToString(" ") }

    /** Entries that were sent keep what was sent, all others have nothing left that a later batch could take for its own. */
    private suspend fun SyncWorld.assertNoTraceOfTheBatch() {
        assertNull(inStore { outbox.batch() })
        assertEquals("0", driver.value("SELECT COUNT(batch_id) + COUNT(last_error) FROM syncable WHERE status <> 'DISCARDED'"))
    }

    @Test
    fun waiting_refused_and_frozen_changes_become_one_entry_per_row() = syncTest {
        mark(ana, ben, cem, dana, student("eva"), student("fay"))
        inStore {
            changes.settle(ben, SyncableStatus.FAILED, "REFUSED")
            changes.settle(student("fay"), SyncableStatus.DISCARDED, "classes~k1")
            val rows = persistentListOf(FrozenRow(cem, 2, "h-cem"), FrozenRow(dana, 3, null), FrozenRow(student("eva"), 1, "h-eva"))
            outbox.freeze(batch, rows)
            outbox.mark("b1", SyncableStatus.UNKNOWN)
        }
        mark(dana, student("eva"))
        inStore { changes.settle(student("eva"), SyncableStatus.FAILED, "REFUSED") }

        inStore { changes.setAsOldCopy() }

        assertEquals(
            listOf(
                "ana OLD_COPY null null",
                "ben OLD_COPY null null",
                "cem OLD_COPY 2 h-cem",
                "dana OLD_COPY 3 null",
                "eva OLD_COPY 1 h-eva",
                "fay DISCARDED null null",
            ),
            entries(),
        )
        assertNoTraceOfTheBatch()
        assertEquals("classes~k1", driver.value("SELECT last_error FROM syncable WHERE k1 = 'fay'"))
        inStore {
            assertEquals(emptyList(), changes.pending())
            assertNull(changes.unsent(ana))
            assertEquals(listOf(ana, ben, cem, dana, student("eva")), changes.ofOldCopy().map { it.key })
            val sent = changes.ofOldCopy()[2]
            assertEquals(listOf(2L, "h-cem", null), listOf(sent.sentRev, sent.sentHash, sent.base))
        }
    }

    /** Status by status, because a batch can be left in each of them. */
    @Test
    fun each_state_of_a_batch_in_flight_wins_over_the_later_edit() =
        listOf(SyncableStatus.SENDING, SyncableStatus.SENT, SyncableStatus.UNKNOWN).forEach { status ->
            syncTest {
                mark(ben, ana)
                inStore {
                    outbox.freeze(batch, persistentListOf(FrozenRow(ana, 2, "h")))
                    outbox.mark("b1", status)
                }
                mark(ana)
                inStore { changes.setAsOldCopy() }
                assertEquals(listOf("ben OLD_COPY null null", "ana OLD_COPY 2 h"), entries(), status.name)
            }
        }

    @Test
    fun rows_that_differ_in_one_id_only_keep_their_own_entries() = syncTest {
        val grades = listOf("c1", "c2").map { RowKey(SyncCollectionType.CriterionGrades, persistentListOf("e1", "ana", it)) }
        mark(*grades.toTypedArray())
        inStore { outbox.freeze(batch, persistentListOf(FrozenRow(grades.first(), 2, "h"))) }
        inStore { changes.setAsOldCopy() }
        assertEquals(grades, inStore { changes.ofOldCopy() }.map { it.key })
    }

    @Test
    fun an_edit_made_afterwards_stands_beside_the_old_entry() = syncTest {
        mark(ana)
        inStore { changes.setAsOldCopy() }
        mark(ana, ana)
        assertEquals(listOf("ana OLD_COPY null null", "ana PENDING null null"), entries())
        inStore { changes.drop(ana) }
        assertEquals(listOf("ana OLD_COPY null null"), entries())
    }

    @Test
    fun a_settled_entry_waits_like_any_other_and_can_be_sent() = syncTest {
        mark(ana, ben)
        inStore { outbox.freeze(batch, persistentListOf(FrozenRow(ana, 2, "h"))) }
        inStore { changes.setAsOldCopy() }

        inStore { changes.settleOldCopy(ana) }

        assertEquals(listOf("ana PENDING null null", "ben OLD_COPY null null"), entries())
        assertNoTraceOfTheBatch()
        inStore { outbox.freeze(FrozenBatch("b2", 1, "{}"), persistentListOf(FrozenRow(ana, 5, "h2"))) }
        assertEquals(listOf(FrozenRow(ana, 5, "h2")), inStore { outbox.rows("b2") })
    }

    @Test
    fun an_entry_beside_an_unsent_one_is_dropped_when_it_is_settled() =
        listOf(SyncableStatus.PENDING, SyncableStatus.FAILED).forEach { status ->
            syncTest {
                mark(ana, ben)
                inStore { changes.setAsOldCopy() }
                mark(ana)
                if (status == SyncableStatus.FAILED) inStore { changes.settle(ana, status, "REFUSED") }

                inStore { changes.settleOldCopy(ana) }

                assertEquals(listOf("ben OLD_COPY null null", "ana $status null null"), entries())
                assertEquals(status, inStore { changes.unsent(ana) })
            }
        }

    @Test
    fun settling_and_dropping_touch_only_the_old_entry_of_the_row() = syncTest {
        mark(ana, ben)
        inStore { changes.setAsOldCopy() }
        mark(ana)
        inStore {
            changes.settleOldCopy(cem)
            changes.dropOldCopy(cem)
            changes.dropOldCopy(ana)
        }
        assertEquals(listOf("ben OLD_COPY null null", "ana PENDING null null"), entries())
    }

    @Test
    fun a_stored_rubric_keeps_its_content_of_the_moment_as_the_base() = syncTest {
        saveRubric("First")
        mark(ana)
        inStore { changes.setAsOldCopy() }
        val base = assertNotNull(baseOfRubric())
        assertEquals("First", nameIn(base))
        assertEquals(listOf(null), inStore { changes.ofOldCopy() }.filter { it.key == ana }.map { it.base })

        saveRubric("Second")

        assertEquals(base, baseOfRubric(), "an edit made afterwards changes nothing in it")
        assertNull(inStore { knownRows.find(rubric) }, "the base of the server's version is another one")
        inStore { changes.dropOldCopy(rubric) }
        inStore { changes.settleOldCopy(rubric) }
        assertEquals("0", driver.value("SELECT COUNT(old_base) FROM syncable"))
    }

    @Test
    fun a_settled_rubric_has_no_base_left() = syncTest {
        saveRubric("First")
        inStore { changes.setAsOldCopy() }
        inStore { changes.settleOldCopy(rubric) }
        assertEquals(listOf("r1 PENDING null null"), entries().filter { it.startsWith("r1") })
        assertEquals("0", driver.value("SELECT COUNT(old_base) FROM syncable"))
    }

    @Test
    fun a_deleted_or_damaged_rubric_has_no_base() = syncTest {
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r1', 'Half', 's', 'NO_SUCH_MODE')")
        mark(RowKey(SyncCollectionType.Rubrics, persistentListOf("gone")))
        inStore { changes.setAsOldCopy() }
        assertEquals(listOf(null, null), inStore { changes.ofOldCopy() }.map { it.base })
    }

    /** A copy of a copy: what was sent stays known, and what the teacher edited in between is old as well now. */
    @Test
    fun a_second_time_there_is_still_one_entry_per_row() = syncTest {
        saveRubric("First")
        mark(ana, ben)
        inStore { outbox.freeze(batch, persistentListOf(FrozenRow(ana, 2, "h"), FrozenRow(rubric, 3, "h-r"))) }
        inStore { changes.setAsOldCopy() }
        mark(ana)
        saveRubric("Second")

        inStore { changes.setAsOldCopy() }

        val expected = listOf("r1 OLD_COPY 3 h-r", "ana OLD_COPY 2 h", "ben OLD_COPY null null")
        assertEquals(expected, entries().filterNot { it.startsWith("scale") })
        assertEquals("Second", nameIn(assertNotNull(baseOfRubric())))
    }

    /** The content of the moment, or null if there is none to come back to. */
    @Test
    fun each_entry_knows_what_the_row_was() = syncTest {
        saveStudent("ana", "Ana")
        saveRubric("First")
        mark(ben)
        inStore { changes.setAsOldCopy() }
        val hashes = listOf(ana, rubric).associateWith { key ->
            ContentHash.of(assertIs<LocalRow.Present>(inStore { localRows.read(key) }).item)
        }
        saveStudent("ana", "Anna")
        saveRubric("Second")

        listOf(ana, rubric).forEach { key -> assertEquals(hashes[key], inStore { changes.oldCopy(key) }?.hash, "$key") }
        assertNull(assertNotNull(inStore { changes.oldCopy(ben) }).hash)
        assertNull(inStore { changes.oldCopy(cem) })
        assertEquals(hashes[ana], inStore { changes.ofOldCopy() }.single { it.key == ana }.hash)
    }

    /** Only a copy of a copy could have both. The frozen one is newer, and the server can have it. */
    @Test
    fun beside_a_frozen_entry_the_old_one_goes() = syncTest {
        mark(ana, ben)
        inStore { outbox.freeze(batch, persistentListOf(FrozenRow(ana, 2, "h2"))) }
        inStore { changes.setAsOldCopy() }
        mark(ana)
        inStore { outbox.freeze(FrozenBatch("b2", 5, "{}"), persistentListOf(FrozenRow(ana, 3, "h3"))) }

        inStore { changes.setAsOldCopy() }

        assertEquals(listOf("ben OLD_COPY null null", "ana OLD_COPY 3 h3"), entries())
        assertNoTraceOfTheBatch()
    }

    /** Without its scale: only the rubric matters here. */
    private suspend fun SyncWorld.saveRubric(name: String) =
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = name)).assertWritten()

    private suspend fun SyncWorld.baseOfRubric(): String? = inStore { changes.ofOldCopy() }.single { it.key == rubric }.base

    private fun nameIn(base: String): String =
        assertIs<SyncItem.Rubric>(SyncBase.read(rubric, base).getOrNull()).rubric.name
}
