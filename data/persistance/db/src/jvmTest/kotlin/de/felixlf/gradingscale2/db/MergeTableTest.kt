package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedAndDeletedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.emptyTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.deletable
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every line of the merge table (§7.1) on real SQL and triggers, for every collection it can meet. Each test names **all**
 * that a pull changed in rows, `syncable`, `sync_row`, `sync_parked` and the cursor, so every other row is a distractor that
 * has to stay as it was.
 */
class MergeTableTest {
    private val cursor = "cursor"

    private fun content(item: SyncItem) = ContentHash.of(item)

    /** Rows below the samples of [deletable] that go with them. */
    private val childrenOf: Map<RowKey, List<RowKey>> = mapOf(
        key(SyncCollectionType.GradeScales, "g0") to listOf(key(SyncCollectionType.Grades, "g0a")),
        key(SyncCollectionType.Classes, "k0") to listOf(key(SyncCollectionType.ClassMembers, "k0", "ben")),
        key(SyncCollectionType.Students, ADA) to listOf(
            key(SyncCollectionType.ClassMembers, "k1", ADA),
            key(SyncCollectionType.ClassMembers, "k2", ADA),
            key(SyncCollectionType.RosterRows, "e1", ADA),
            key(SyncCollectionType.RosterRows, "e2", ADA),
            key(SyncCollectionType.RosterRows, "e3", ADA),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
            key(SyncCollectionType.CriterionGrades, "e2", ADA, "d1"),
            key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b"),
        ),
        key(SyncCollectionType.Evaluations, "e1") to listOf(
            key(SyncCollectionType.RosterRows, "e1", ADA),
            key(SyncCollectionType.RosterRows, "e1", "ben"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
            key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a"),
        ),
    )

    /** [deletable] with a rubric that no evaluation has: one in use does not go. */
    private val unneeded = deletable.map { if (it is SyncItem.Rubric) SyncRowSamples.unusedRubric else it }

    private fun unneededTest(item: SyncItem, block: suspend PullTestDevice.() -> Unit) = syncedTest {
        if (item == SyncRowSamples.unusedRubric) {
            account.put(item, rev = 3)
            assertPull()
        }
        block()
    }

    /** The server gets tombstones for the children. Those of a class wait for the next pull ([ServerOrphansTest]). */
    private fun rowsGone(key: RowKey): Map<String, String> {
        val children = childrenOf[key].orEmpty()
        val marked = children.filter { it.collection != SyncCollectionType.ClassMembers || key.collection != SyncCollectionType.Classes }
        return (children + key).associate { row(it) to GONE } + marked.associate { entry(it) to PENDING }
    }

    /** A rubric and a class keep what this device knew of their content, because they may have to come back. */
    private fun knownDeleted(item: SyncItem, rev: Long) =
        known(item.key) to dead(rev, base = item.takeIf { SyncBase.isKept(it.key.collection) })

    private suspend fun PullTestDevice.fail(key: RowKey) = world.inStore { changes.settle(key, SyncableStatus.FAILED, "REFUSED") }

    private suspend fun PullTestDevice.damageRubric(id: String = "r1") =
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = '$id'")

    private fun assertChanged(expected: Map<String, String>, changed: Map<String, String>, message: String = "") =
        assertEquals(expected.toSortedMap(), changed.toSortedMap(), message)

    /** An evaluation that comes back alone gets the members of its class ([RosterRepairTest]). Their entries were tombstones. */
    private fun membersOnRosterOf(item: SyncItem): Map<String, String> =
        if (item is SyncItem.Evaluation) {
            listOf("ben", ADA).mapIndexed { index, id -> SyncItem.RosterRow(item.id, id, position = index, leftClass = false) }
                .associate { row(it.key) to content(it) }
        } else {
            emptyMap()
        }

    // Line 0

    @Test
    fun line_0_a_known_revision_is_skipped() = deletable.forEach { item ->
        listOf(3L, 2L).forEach { rev ->
            syncedTest {
                val changed = changesOf {
                    account.put(version(item, 1), rev)
                    assertPull(isNews = false)
                }
                assertChanged(mapOf(cursor to "${account.now}"), changed, "${item.key} $rev")
            }
        }
        syncedTest {
            account.put(version(item, 1), rev = 4)
            val changed = changesOf { assertPull() }
            assertEquals(content(version(item, 1)), changed[row(item.key)], "one higher: ${item.key}")
        }
    }

    @Test
    fun line_0_a_known_tombstone_is_skipped() = deletable.forEach { item ->
        syncedTest {
            account.delete(item.key, rev = 4)
            assertPull()
            // Undone here: the row is back and has to be sent, whatever the old tombstone says.
            edit(item)
            val changed = changesOf {
                account.delete(item.key, rev = 4)
                assertPull(isNews = false)
            }
            assertChanged(membersOnRosterOf(item) + (cursor to "${account.now}"), changed, "${item.key}")
        }
    }

    @Test
    fun line_0_an_unreadable_row_with_a_known_revision_is_skipped() = syncedTest {
        val student = ServerAccount.encoded(SyncCollectionType.Students, ADA)
        val broken = listOf("""{"c":"students","rev":2}""", """{"c":"students","rev":3}""")
        broken.forEach { source ->
            val changed = changesOf {
                account.putRaw(student) { Json.parseToJsonElement(source).with("updatedAt", it) }
                assertPull(isNews = false)
            }
            assertChanged(mapOf(cursor to "${account.now}"), changed, source)
        }
        assertEquals(emptyList(), reports)
    }

    // Line 1

    @Test
    fun line_1_a_clean_row_takes_the_server_content() = deletable.forEach { item ->
        syncedTest {
            val server = version(item, 1)
            val changed = changesOf {
                account.put(server, rev = 7)
                assertPull()
            }
            val expected = mapOf(row(item.key) to content(server), known(item.key) to alive(server, 7), cursor to "${account.now}")
            assertChanged(expected, changed, "${item.key}")
        }
    }

    @Test
    fun line_1_a_row_that_is_not_here_is_inserted() = emptyTest {
        account.put(SyncRowSamples.all, rev = 2)
        val changed = changesOf { assertPull() }
        val expected = SyncRowSamples.all.flatMap { listOf(row(it.key) to content(it), known(it.key) to alive(it, 2)) }
        assertChanged(expected.toMap() + (cursor to "${account.now}") + ("epoch" to "1"), changed)
    }

    @Test
    fun line_1_a_row_revived_after_its_tombstone_comes_back() = unneeded.forEach { item ->
        unneededTest(item) {
            account.delete(item.key, rev = 4)
            assertPull()
            val changed = changesOf {
                account.put(item, rev = 5)
                assertPull()
            }
            val expected = mapOf(row(item.key) to content(item), known(item.key) to alive(item, 5), cursor to "${account.now}")
            assertChanged(expected + membersOnRosterOf(item), changed, "${item.key}")
        }
    }

    /** Saving a rubric unchanged marks it. That must not win over the edit of the other device. */
    @Test
    fun line_1_an_entry_without_a_change_does_not_protect_the_row() = deletable.forEach { item ->
        listOf(false, true).forEach { isFailed ->
            syncedTest {
                mark(item.key, SyncRowSamples.all.first().key)
                if (isFailed) fail(item.key)
                val server = version(item, 1)
                val changed = changesOf {
                    account.put(server, rev = 4)
                    assertPull()
                }
                val expected = mapOf(
                    row(item.key) to content(server),
                    entry(item.key) to GONE,
                    known(item.key) to alive(server, 4),
                    cursor to "${account.now}",
                )
                assertChanged(expected, changed, "${item.key}")
            }
        }
    }

    @Test
    fun line_1_the_server_content_repairs_a_damaged_rubric() = listOf(true, false).forEach { hasEntry ->
        syncedTest {
            damageRubric()
            if (!hasEntry) world.inStore { changes.drop(SyncRowSamples.rubric.key) }
            val server = version(SyncRowSamples.rubric, 1)
            val changed = changesOf {
                account.put(server, rev = 4)
                assertPull()
            }
            val expected = mapOf(
                row(server.key) to content(server),
                known(server.key) to alive(server, 4),
                cursor to "${account.now}",
            ) + if (hasEntry) mapOf(entry(server.key) to GONE) else emptyMap()
            assertChanged(expected, changed)
        }
    }

    /** The shipped scales have the same ids on every device and are on none of them marked. */
    @Test
    fun line_1_an_untouched_row_the_server_never_had_from_here_takes_its_content() = emptyTest {
        val builtIn = SyncItem.GradeScale("builtin-1", "Shipped", 15.0, sortKey = 1)
        world.inStore {
            state.setCapture(false)
            rowWriter.write(builtIn)
            state.setCapture(true)
        }
        val server = builtIn.copy(name = "Renamed elsewhere")
        account.put(server, rev = 1)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            row(server.key) to content(server),
            known(server.key) to alive(server, 1),
            cursor to "${account.now}",
            "epoch" to "1",
        )
        assertChanged(expected, changed)
    }

    // Line 2

    @Test
    fun line_2_a_clean_row_is_deleted_with_its_children() = unneeded.forEach { item ->
        unneededTest(item) {
            val changed = changesOf {
                account.delete(item.key, rev = 4)
                assertPull()
            }
            val expected = rowsGone(item.key) + knownDeleted(item, rev = 4) + (cursor to "${account.now}")
            assertChanged(expected, changed, "${item.key}: the children stay known as alive, as the server has them")
        }
    }

    @Test
    fun line_2_an_unsent_child_is_discarded_with_the_cause() = syncedTest {
        val pending = SyncRowSamples.criterionGrade
        val failed = key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b")
        val onlyMarked = SyncRowSamples.member.key
        val deletedHere = key(SyncCollectionType.ClassMembers, "k2", ADA)
        val ofBen = SyncRowSamples.all.first { it is SyncItem.CriterionGrade && it.studentId == "ben" }
        edit(version(pending, 1), version(SyncRowSamples.all.first { it.key == failed }, 1), version(ofBen, 1))
        fail(failed)
        mark(onlyMarked)
        delete(deletedHere)

        val ada = SyncRowSamples.student
        val changed = changesOf {
            account.delete(ada.key, rev = 4)
            assertPull()
        }
        val unchanged = setOf(row(deletedHere), entry(deletedHere), entry(onlyMarked))
        val expected = rowsGone(ada.key) - unchanged + knownDeleted(ada, 4) + mapOf(
            entry(pending.key) to discardedAndDeletedBy(ada.key),
            entry(failed) to discardedAndDeletedBy(ada.key),
            cursor to "${account.now}",
        )
        assertChanged(expected, changed, "the deleted member keeps its entry, and Ben's grade is not touched")
        listOf(deletedHere, onlyMarked).forEach { assertEquals(PENDING, snapshot()[entry(it)]) }
        assertEquals(PENDING, snapshot()[entry(ofBen.key)])
    }

    @Test
    fun line_2_a_tombstone_of_a_row_that_was_never_here_is_remembered() = emptyTest {
        SyncRowVariants.deletable.forEach { item ->
            val changed = changesOf {
                account.delete(item.key, rev = 4)
                assertPull()
            }
            assertChanged(mapOf(known(item.key) to dead(4), cursor to "${account.now}"), changed - "epoch", "${item.key}")
        }
    }

    @Test
    fun line_2_the_content_of_a_deleted_class_is_kept() = syncedTest {
        val club = deletable.first { it is SyncItem.SchoolClass }
        val other = key(SyncCollectionType.Classes, "k9")
        account.delete(club.key, rev = 4, kept = version(club, 1))
        account.delete(other, rev = 4)
        val changed = changesOf { assertPull() }
        assertEquals(dead(4, base = version(club, 1)), changed[known(club.key)], "what the tombstone says")
        assertEquals(dead(4), changed[known(other)], "nothing is known of it")

        account.delete(club.key, rev = 5)
        assertPull()
        assertEquals(dead(5, base = version(club, 1)), snapshot()[known(club.key)], "without content the last one stays")
    }

    @Test
    fun line_2_a_damaged_row_without_an_entry_is_deleted() = unneededTest(SyncRowSamples.unusedRubric) {
        val unused = SyncRowSamples.unusedRubric
        damageRubric(unused.key.components.single())
        world.inStore { changes.drop(unused.key) }
        val changed = changesOf {
            account.delete(unused.key, rev = 4)
            assertPull()
        }
        assertChanged(rowsGone(unused.key) + knownDeleted(unused, 4) + (cursor to "${account.now}"), changed)
    }

    @Test
    fun line_2_an_entry_without_a_change_is_dropped() = unneeded.forEach { item ->
        unneededTest(item) {
            mark(item.key)
            val changed = changesOf {
                account.delete(item.key, rev = 4)
                assertPull()
            }
            assertChanged(rowsGone(item.key) + knownDeleted(item, 4) + mapOf(entry(item.key) to GONE, cursor to "${account.now}"), changed)
        }
    }

    /** The content is that of the tombstone, which this device may never have seen. */
    @Test
    fun line_2_a_rubric_in_use_stays_and_is_sent_again() = syncedTest {
        val rubric = SyncRowSamples.rubric
        val last = version(rubric, 1)
        val changed = changesOf {
            account.delete(rubric.key, rev = 4, kept = last)
            assertPull()
        }
        val expected = mapOf(
            row(rubric.key) to content(last),
            entry(rubric.key) to PENDING,
            known(rubric.key) to dead(4, base = last),
            cursor to "${account.now}",
        )
        assertChanged(expected, changed)
        assertChanged(emptyMap(), changesOf { assertPull(isNews = false) }, "the tombstone comes again")
    }

    // Line 3

    /** The example of §7.1: the phone sets 3 offline, the laptop has sent 2. The phone keeps 3 and builds on the new rev. */
    @Test
    fun line_3_an_unsent_change_stays_and_learns_the_revision() = deletable.forEach { item ->
        listOf(PENDING, "FAILED by REFUSED").forEach { status ->
            syncedTest {
                edit(version(item, 3))
                if (status != PENDING) fail(item.key)
                val changed = changesOf {
                    account.put(version(item, 2), rev = 4)
                    assertPull()
                }
                assertChanged(mapOf(known(item.key) to alive(version(item, 2), 4), cursor to "${account.now}"), changed, "${item.key}")
                assertEquals(content(version(item, 3)), snapshot()[row(item.key)])
                assertEquals(status, snapshot()[entry(item.key)])
            }
        }
    }

    @Test
    fun line_3_the_same_change_on_both_devices_needs_no_push() = deletable.forEach { item ->
        syncedTest {
            edit(version(item, 1))
            val changed = changesOf {
                account.put(version(item, 1), rev = 4)
                assertPull()
            }
            val expected = mapOf(
                entry(item.key) to GONE,
                known(item.key) to alive(version(item, 1), 4),
                cursor to "${account.now}",
            )
            assertChanged(expected, changed, "${item.key}")
        }
    }

    @Test
    fun line_3_a_row_the_server_was_not_known_to_have_stays_too() = emptyTest {
        val here = SyncRowSamples.scale
        edit(here)
        account.put(version(here, 1), rev = 6)
        val changed = changesOf { assertPull() }
        val expected = mapOf(known(here.key) to alive(version(here, 1), 6), cursor to "${account.now}", "epoch" to "1")
        assertChanged(expected, changed)
    }

    // Line 4

    @Test
    fun line_4_delete_wins_over_an_unsent_change() = unneeded.forEach { item ->
        listOf(false, true).forEach { isFailed ->
            unneededTest(item) {
                val neighbour = SyncRowSamples.all.first { it is SyncItem.Student && it.id == "ben" }
                edit(version(neighbour, 1), version(item, 1))
                if (isFailed) fail(item.key)
                val changed = changesOf {
                    account.delete(item.key, rev = 4)
                    assertPull()
                }
                // Nobody made a change to a roster row.
                val end = if (item is SyncItem.RosterRow) PullTestDevice.GONE else discardedBy(item.key)
                val expected = rowsGone(item.key) + knownDeleted(item, 4) +
                    mapOf(entry(item.key) to end, cursor to "${account.now}")
                assertChanged(expected, changed, "${item.key}")
                assertEquals(PENDING, snapshot()[entry(neighbour.key)])
            }
        }
    }

    @Test
    fun line_4_the_unsent_children_are_discarded_too() = syncedTest {
        val exam = SyncRowSamples.evaluation
        edit(version(exam, 1), version(SyncRowSamples.criterionGrade, 1))
        val changed = changesOf {
            account.delete(exam.key, rev = 4)
            assertPull()
        }
        val expected = rowsGone(exam.key) + knownDeleted(exam, 4) + mapOf(
            entry(exam.key) to discardedBy(exam.key),
            entry(SyncRowSamples.criterionGrade.key) to discardedAndDeletedBy(exam.key),
            cursor to "${account.now}",
        )
        assertChanged(expected, changed)
    }

    /** It may have been the teacher's work. */
    @Test
    fun line_4_a_damaged_row_with_an_entry_is_discarded() = unneededTest(SyncRowSamples.unusedRubric) {
        val rubric = SyncRowSamples.unusedRubric
        damageRubric(rubric.key.components.single())
        val changed = changesOf {
            account.delete(rubric.key, rev = 4)
            assertPull()
        }
        val expected = rowsGone(rubric.key) + knownDeleted(rubric, 4) +
            mapOf(entry(rubric.key) to discardedBy(rubric.key), cursor to "${account.now}")
        assertChanged(expected, changed)
    }

    @Test
    fun line_4_a_refused_delete_leaves_the_entries_as_they_were() = syncedTest {
        edit(version(SyncRowSamples.evaluation, 1), version(SyncRowSamples.criterionGrade, 1))
        world.driver.failOn = "DELETE FROM evaluation WHERE"
        val changed = changesOf {
            account.delete(SyncRowSamples.evaluation.key, rev = 4)
            assertPull()
        }
        val waiting = parked(SyncRowSamples.evaluation.key) to waits(ParkReason.REFUSED, 4)
        assertChanged(mapOf(waiting, cursor to "${account.now}"), changed)
    }

    /** [version] renames it; the other device has given it a new subject before the deletion. */
    @Test
    fun line_4_an_unsent_edit_of_a_rubric_in_use_is_merged_with_its_tombstone() = listOf(false, true).forEach { isFailed ->
        syncedTest {
            val rubric = SyncRowSamples.rubric
            edit(version(rubric, 1))
            if (isFailed) fail(rubric.key)
            val last = rubric.copy(rubric = rubric.rubric.copy(subject = "Latin"))
            val merged = rubric.copy(rubric = rubric.rubric.copy(name = "Version 1", subject = "Latin"))
            val changed = changesOf {
                account.delete(rubric.key, rev = 4, kept = last)
                assertPull()
            }
            val expected = mapOf(
                row(rubric.key) to content(merged),
                known(rubric.key) to dead(4, base = last),
                cursor to "${account.now}",
            ) + if (isFailed) mapOf(entry(rubric.key) to PENDING) else emptyMap()
            assertChanged(expected, changed, "$isFailed")
            assertEquals(PENDING, snapshot()[entry(rubric.key)])
        }
    }

    // Line 5

    @Test
    fun line_5_an_unsent_deletion_stays_deleted() = deletable.forEach { item ->
        syncedTest {
            delete(item.key)
            val changed = changesOf {
                account.put(version(item, 1), rev = 4)
                assertPull()
            }
            assertChanged(mapOf(known(item.key) to alive(version(item, 1), 4), cursor to "${account.now}"), changed, "${item.key}")
            assertEquals(PENDING, snapshot()[entry(item.key)], "its tombstone is still sent, with rev 5")
        }
    }

    @Test
    fun line_5_a_row_made_and_deleted_here_and_never_sent_is_clean() = emptyTest {
        val scale = SyncRowSamples.scale
        edit(scale)
        delete(scale.key)
        account.put(version(scale, 1), rev = 1)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            row(scale.key) to content(version(scale, 1)),
            entry(scale.key) to GONE,
            known(scale.key) to alive(version(scale, 1), 1),
            cursor to "${account.now}",
            "epoch" to "1",
        )
        assertChanged(expected, changed)
    }

    /** Asked for its parents first, the member would be parked, held, and its tombstone never sent. */
    @Test
    fun line_5_goes_before_the_question_for_the_parents() = syncedTest {
        val member = SyncItem.ClassMember("k0", "ben", position = 0)
        delete(key(SyncCollectionType.Classes, "k0"))
        val changed = changesOf {
            account.put(version(member, 1), rev = 4)
            assertPull()
        }
        assertChanged(mapOf(known(member.key) to alive(version(member, 1), 4), cursor to "${account.now}"), changed)
        assertEquals(PENDING, snapshot()[entry(member.key)])
    }

    // Line 6

    @Test
    fun line_6_both_deleted_leaves_nothing_to_do() = unneeded.forEach { item ->
        unneededTest(item) {
            delete(item.key)
            val changed = changesOf {
                account.delete(item.key, rev = 4)
                assertPull()
            }
            assertChanged(mapOf(entry(item.key) to GONE, knownDeleted(item, 4), cursor to "${account.now}"), changed, "${item.key}")
        }
    }

    /** The server's last version. Without a readable one, what this device had synced last, never an unsent edit. */
    @Test
    fun the_base_of_a_rubric_is_the_content_of_its_tombstone() {
        val rubric = SyncRowSamples.rubric
        val newer = version(rubric, 1)
        val deletions: List<Pair<SyncItem, PullTestDevice.(rev: Long) -> Unit>> = listOf(
            newer to { rev -> account.delete(rubric.key, rev, kept = newer) },
            rubric to { rev -> account.delete(rubric.key, rev) },
            rubric to { rev ->
                val damaged = Json.parseToJsonElement("""{"c":"rubrics","s":1,"by":"laptop","deletedAt":1,"v":{"id":"r1"}}""")
                account.putRaw("rubrics~r1") { damaged.with("rev", rev).with("updatedAt", it) }
            },
        )
        deletions.forEachIndexed { index, (expected, deleteThere) ->
            syncedTest {
                edit(version(rubric, 2))
                deleteThere(4)
                assertPull()
                assertEquals(dead(4, base = expected), snapshot()[known(rubric.key)], "$index")
                account.delete(rubric.key, rev = 5, kept = version(rubric, 3))
                assertPull()
                assertEquals(dead(5, base = version(rubric, 3)), snapshot()[known(rubric.key)], "$index: the newest counts")
            }
        }
    }

    private fun JsonElement.with(field: String, value: Long) =
        JsonObject(this as JsonObject + (field to JsonPrimitive(value)))
}
