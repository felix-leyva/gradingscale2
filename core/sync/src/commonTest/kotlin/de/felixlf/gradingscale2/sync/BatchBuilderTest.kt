package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.OldCopyEntry
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BatchBuilderTest {
    private val sut = BatchBuilder("phone")
    private val schoolClass = SyncItem.SchoolClass("k1", "9b", archived = false, sortKey = 1)
    private val ana = SyncItem.Student("ana", "Ana", sortKey = 1)
    private val ben = SyncItem.Student("ben", "Ben", sortKey = 2)
    private val evaluation = SyncItem.Evaluation("e1", "r1", "Exam", "k1", sortKey = 1)
    private val rosterRow = SyncItem.RosterRow("e1", "ana", position = 0, leftClass = false)
    private val grade = SyncItem.CriterionGrade("e1", "ana", "c1", "l1")
    private val rubricKey = RowKey(SyncCollectionType.Rubrics, persistentListOf("r1"))

    private fun known(key: RowKey, rev: Long = 1, isDeleted: Boolean = false, hash: String? = "old", base: String? = null) =
        KnownRow(key, rev, isDeleted, hash, base)

    private fun encoded(key: RowKey) = RowKeyCodec.encode(key).getOrElse { error("$it") }

    private fun keysOf(rows: List<BatchRow>) = rows.map { it.frozen.key }

    private suspend fun keysOf(transaction: ReadingTransaction) = keysOf(sut.build(transaction))

    private fun students(count: Int) = (1..count).map { SyncItem.Student("s$it", "Name", sortKey = it.toLong()) }

    @Test
    fun parents_go_before_children_and_tombstones_last_with_children_first() = runTest {
        val gone = listOf(
            SyncItem.Student("cem", "", 1).key,
            SyncItem.ClassMember("k2", "cem", 0).key,
            SyncItem.SchoolClass("k2", "", false, 1).key,
        )
        val upserts = listOf(grade, rosterRow, ben, evaluation, ana, schoolClass)
        val transaction = ReadingTransaction(
            pending = listOf(gone[0], grade.key, gone[1]) + upserts.drop(1).map { it.key } + gone[2],
            present = upserts,
            known = gone.map { known(it) } + known(rubricKey),
        )

        assertEquals(
            listOf(schoolClass, ben, ana, evaluation, rosterRow, grade).map { it.key } + listOf(gone[1], gone[0], gone[2]),
            keysOf(transaction),
        )
        assertEquals(emptyList(), transaction.dropped + transaction.failed)
    }

    @Test
    fun a_row_carries_the_next_rev_and_the_hash_of_what_is_sent() = runTest {
        val rows = sut.build(
            ReadingTransaction(
                pending = listOf(ben.key, ana.key, schoolClass.key),
                present = listOf(ana, ben),
                known = listOf(known(ana.key, rev = 4), known(schoolClass.key, rev = 7)),
            ),
        )

        assertEquals(
            listOf(
                FrozenRow(ben.key, rev = 1, hash = ContentHash.of(ben)),
                FrozenRow(ana.key, rev = 5, hash = ContentHash.of(ana)),
                FrozenRow(schoolClass.key, rev = 8, hash = null),
            ),
            rows.map { it.frozen },
        )
        assertEquals(listOf(1L, 5L, 8L), rows.map { it.write.rev })
        assertEquals(listOf("students~ben", "students~ana", "classes~k1"), rows.map { it.write.key })
        assertEquals(SyncRowEncoder.encode(ana).getOrNull(), assertIs<RowWrite.Upsert>(rows[1].write).row)
        assertEquals(SyncCollectionType.Classes, assertIs<RowWrite.Tombstone>(rows[2].write).collection)
    }

    @Test
    fun the_tombstone_of_a_class_or_a_rubric_keeps_the_version_of_the_server() = runTest {
        val classes = listOf("with", "without", "broken").map { schoolClass.copy(id = it) }
        val rubrics = listOf("with", "without", "broken", "half", "other").map { rubricOf(it) }
        val student = ana.key
        val rows = sut.build(
            ReadingTransaction(
                pending = classes.map { it.key } + rubrics.map { it.key } + student,
                known = listOf(
                    known(classes[0].key, base = SyncBase.of(classes[0])),
                    known(classes[1].key, base = null),
                    known(classes[2].key, base = "{"),
                    known(rubrics[0].key, base = SyncBase.of(rubrics[0])),
                    known(rubrics[1].key, base = null),
                    known(rubrics[2].key, base = "{"),
                    known(rubrics[3].key, base = """{"id":"half"}"""),
                    known(rubrics[4].key, base = SyncBase.of(rubrics[0])),
                    known(student),
                ),
            ),
        )

        val kept = rows.associate { it.write.key to assertIs<RowWrite.Tombstone>(it.write).keptContent }
        assertEquals(
            mapOf(
                "classes~with" to SyncRowEncoder.encode(classes[0]).getOrNull()!!.fields["v"],
                "classes~without" to null,
                "classes~broken" to null,
                "rubrics~with" to SyncRowEncoder.encode(rubrics[0]).getOrNull()!!.fields["v"],
                "rubrics~without" to null,
                "rubrics~broken" to null,
                "rubrics~half" to null,
                "rubrics~other" to null,
                "students~ana" to null,
            ),
            kept,
        )
    }

    @Test
    fun rows_with_nothing_to_send_are_dropped() = runTest {
        val transaction = ReadingTransaction(
            pending = listOf(ana.key, ben.key, schoolClass.key),
            present = listOf(ana, ben),
            known = listOf(known(ana.key, hash = ContentHash.of(ana))),
            heldKeys = setOf(encoded(ana.key)),
        )

        assertEquals(listOf(ben.key), keysOf(transaction))
        assertEquals(listOf(schoolClass.key, ana.key), transaction.dropped, "created and deleted; saved as it was")
        assertEquals(emptyList(), transaction.failed)
    }

    /** The deletion of a row that the server may have, sent without an answer: only its version can tell (#117). */
    @Test
    fun a_row_of_an_old_copy_that_is_gone_since_waits_and_others_without_a_change_end() = runTest {
        fun oldCopy(key: RowKey, hash: String?) = OldCopyEntry(key, sentRev = 1, sentHash = "sent", hash = hash, base = null)
        val (neverOld, deletedBefore, goneSince) = students(3).map { it.key }
        val transaction = ReadingTransaction(
            pending = listOf(ana.key, neverOld, deletedBefore, goneSince),
            present = listOf(ana),
            known = listOf(known(ana.key, hash = ContentHash.of(ana))),
            oldCopies = listOf(
                oldCopy(ana.key, hash = ContentHash.of(ana)),
                oldCopy(deletedBefore, hash = null),
                oldCopy(goneSince, hash = "then"),
            ),
        )

        assertEquals(emptyList(), keysOf(transaction))
        assertEquals(listOf(ana.key, neverOld, deletedBefore), transaction.dropped)
        assertEquals(emptyList(), transaction.failed)
    }

    @Test
    fun a_row_that_can_never_be_sent_fails_with_a_code() = runTest {
        val longId = "x".repeat(600)
        val items = listOf(
            SyncItem.GradeScale("no-points", "Scale", totalPoints = 0.0, sortKey = 1),
            SyncItem.Student(longId, "Long", 1),
            SyncItem.Student("a\uD800", "Lone surrogate", 1),
        )
        val transaction = ReadingTransaction(
            pending = items.map { it.key } + rubricKey + ana.key,
            present = items + ana,
            damaged = setOf(rubricKey),
            known = listOf(known(rubricKey)),
        )

        assertEquals(listOf(ana.key), keysOf(transaction), "and the damaged rubric is no tombstone")
        assertEquals(
            listOf(
                "no-points: FAILED INVALID_VALUE",
                "r1: FAILED DAMAGED",
                "$longId: FAILED KEY_TOO_LONG",
                "a\uD800: FAILED KEY_UNENCODABLE",
            ),
            transaction.failed,
        )
        assertEquals(emptyList(), transaction.dropped)
    }

    @Test
    fun a_child_waits_until_each_parent_is_alive_on_the_server_or_in_the_batch() = runTest {
        suspend fun sent(vararg known: KnownRow, pending: List<SyncItem> = emptyList(), heldTombstones: Set<String> = emptySet()): Boolean {
            val transaction = ReadingTransaction(
                pending = listOf(evaluation.key) + pending.map { it.key },
                present = pending + evaluation,
                known = known.toList(),
                heldTombstoneKeys = heldTombstones,
            )
            val rows = sut.build(transaction)
            assertEquals(emptyList(), transaction.failed + transaction.dropped.map { "$it" })
            return evaluation.key in keysOf(rows)
        }
        val rubric = known(rubricKey)
        val onServer = known(schoolClass.key)

        assertEquals(true, sent(rubric, onServer))
        assertEquals(true, sent(rubric, pending = listOf(schoolClass)))
        assertEquals(true, sent(rubric, known(schoolClass.key, isDeleted = true), pending = listOf(schoolClass)), "comes back")
        assertEquals(false, sent(rubric))
        assertEquals(false, sent(onServer), "the first parent is missing")
        assertEquals(false, sent(rubric, known(schoolClass.key, isDeleted = true)))
        assertEquals(false, sent(rubric, onServer, heldTombstones = setOf("students~x", "classes~k1")), "deleted elsewhere")
        assertEquals(true, sent(rubric, onServer, heldTombstones = setOf("classes~k2")))
    }

    @Test
    fun a_held_row_waits_and_its_children_do_not() = runTest {
        val transaction = ReadingTransaction(
            pending = listOf(evaluation.key, schoolClass.key, ana.key, ben.key),
            present = listOf(evaluation, schoolClass, ben),
            known = listOf(known(rubricKey), known(schoolClass.key), known(ana.key)),
            heldKeys = setOf("classes~k1", "students~ana"),
        )

        assertEquals(listOf(ben.key, evaluation.key), keysOf(transaction))
        assertEquals(emptyList(), transaction.dropped + transaction.failed)
    }

    /** A bad parent alone is the error. */
    @Test
    fun the_children_of_a_failed_parent_wait_without_an_error() = runTest {
        val badClass = schoolClass.copy(id = "x".repeat(600))
        val child = evaluation.copy(classId = badClass.id)
        val transaction = ReadingTransaction(
            pending = listOf(child.key, badClass.key),
            present = listOf(badClass, child),
            known = listOf(known(rubricKey)),
        )

        assertEquals(emptyList(), keysOf(transaction))
        assertEquals(listOf("${badClass.id}: FAILED KEY_TOO_LONG"), transaction.failed)
    }

    @Test
    fun a_batch_has_500_rows_and_reads_no_more() = runTest {
        listOf(499 to 499, 500 to 500, 501 to 500).forEach { (pendingCount, expected) ->
            val items = students(pendingCount)
            val transaction = ReadingTransaction(items.map { it.key }, items)

            assertEquals(items.take(expected).map { it.key }, keysOf(transaction))
            assertEquals(expected, transaction.readKeys.size)
        }
    }

    @Test
    fun tombstones_only_fill_the_room_after_all_upserts() = runTest {
        val gone = listOf(schoolClass.key, SyncItem.ClassMember("k1", "cem", 0).key)
        suspend fun build(upsertCount: Int): List<RowKey> {
            val items = students(upsertCount)
            return keysOf(ReadingTransaction(gone + items.map { it.key }, items, known = gone.map { known(it) }))
        }

        assertEquals(gone.reversed(), build(498).drop(498))
        assertEquals(gone.takeLast(1), build(499).drop(499), "the child first")
        assertEquals(500, build(500).size)
        assertEquals(emptyList(), build(501).filter { it in gone })
    }

    @Test
    fun more_than_500_tombstones_go_in_several_batches() = runTest {
        val keys = students(501).map { it.key }
        assertEquals(keys.take(500), keysOf(ReadingTransaction(keys, known = keys.map { known(it) })))
    }

    private fun studentOfSize(id: String, bytes: Int): SyncItem.Student {
        val empty = SyncItem.Student(id, "", sortKey = 1)
        return empty.copy(name = "a".repeat(bytes - sizeOf(empty)))
    }

    private fun sizeOf(item: SyncItem): Int =
        SyncBatchEncoder.sizeOf(RowWrite.Upsert(SyncRowEncoder.encode(item).getOrElse { error("$it") }, rev = 1), "phone")

    private suspend fun idsOf(vararg items: SyncItem): List<String> =
        sut.build(ReadingTransaction(items.map { it.key }, items.toList())).map { it.frozen.key.components.first() }

    @Test
    fun a_batch_ends_at_one_megabyte() = runTest {
        val half = studentOfSize("half", 500_000)

        assertEquals(listOf("half", "fits"), idsOf(half, studentOfSize("fits", 500_000)))
        assertEquals(listOf("half"), idsOf(half, studentOfSize("over", 500_001)))
        assertEquals(listOf("half"), idsOf(half, studentOfSize("over", 500_001), ana), "a row behind it does not overtake")
    }

    @Test
    fun a_row_too_large_for_any_batch_goes_alone() = runTest {
        val huge = studentOfSize("huge", 1_500_000)

        assertEquals(listOf("huge"), idsOf(huge, ana))
        assertEquals(listOf("ana"), idsOf(ana, huge, ben))
    }

    @Test
    fun rows_with_the_same_parents_look_them_up_once() = runTest {
        val rosterRows = (1..3).map { rosterRow.copy(studentId = "s$it") }
        val transaction = ReadingTransaction(
            pending = rosterRows.map { it.key },
            present = rosterRows,
            known = listOf(known(evaluation.key)) + students(3).map { known(it.key) },
        )

        assertEquals(rosterRows.map { it.key }, keysOf(transaction))
        assertEquals(1, transaction.lookedUpKeys.count { it == evaluation.key })
    }

    @Test
    fun a_scope_names_the_rows_and_how_many() = runTest {
        val items = students(5)
        val keys = items.map { it.key }
        suspend fun build(scope: BatchScope) = keysOf(sut.build(ReadingTransaction(keys, items), scope))

        assertEquals(listOf(keys[1], keys[3]), build(BatchScope(candidates = setOf(keys[3], keys[1]))))
        assertEquals(keys.take(1), build(BatchScope(maxRows = 1)))
        assertEquals(keys.take(3), build(BatchScope(maxRows = 3)))
        assertEquals(keys.drop(1), build(BatchScope(leftOut = setOf(keys[0]))))
        assertEquals(listOf(keys[1]), build(BatchScope(candidates = keys.take(2).toSet(), leftOut = setOf(keys[0]))))
        assertEquals(emptyList(), build(BatchScope(candidates = emptySet())))
    }

    @Test
    fun the_rows_of_a_closed_group_wait_and_their_children_too() = runTest {
        val member = SyncItem.ClassMember("k1", "ana", position = 0)
        val transaction = ReadingTransaction(
            pending = listOf(member.key, ana.key, ben.key, schoolClass.key),
            present = listOf(ana, schoolClass, member),
            known = listOf(known(ben.key)),
        )
        suspend fun build(isDeletion: Boolean) =
            keysOf(sut.build(transaction, BatchScope(closedGroups = setOf(RowGroup(SyncCollectionType.Students, isDeletion)))))

        assertEquals(listOf(schoolClass.key, ben.key), build(isDeletion = false), "deletions are another group")
        assertEquals(listOf(schoolClass.key, ana.key, member.key), build(isDeletion = true))
        assertEquals(emptyList(), transaction.dropped + transaction.failed)
    }

    @Test
    fun nothing_pending_builds_nothing() = runTest {
        assertEquals(emptyList(), keysOf(ReadingTransaction(pending = emptyList())))
    }

    // A grade needs its criterion on the server

    private fun rubric(name: String, vararg criteria: Criterion) = SyncItem.Rubric(
        Rubric("r1", name, gradeScaleId = "g1", levelMode = LevelMode.OnePerGrade, criteria = persistentListOf(*criteria)),
        sortKey = 1,
    )

    private fun rubricOf(id: String) = rubric("Oral exam", oldCriterion).let { it.copy(rubric = it.rubric.copy(id = id)) }

    private val oldCriterion = Criterion("c1", "Old", 1.0)
    private val split = oldCriterion.copy(subCriteria = persistentListOf(Criterion("c1a", "New", 0.5), Criterion("c1b", "Newer", 0.5)))
    private val onServer = rubric("Old", oldCriterion)
    private val gradeOnOld = grade.copy(evaluationId = "e2")
    private val gradeOnNew = grade.copy(criterionId = "c1a")

    /** Which grades go. The evaluation e2 uses the rubric too, and e3 another one whose content nobody knows. */
    private suspend fun gradesSent(
        local: SyncItem.Rubric?,
        base: SyncItem.Rubric? = onServer,
        isRubricFailed: Boolean = false,
        isRubricPending: Boolean = false,
        scope: BatchScope = BatchScope(),
        grades: List<SyncItem.CriterionGrade> = listOf(gradeOnNew, gradeOnOld),
    ): List<SyncItem.CriterionGrade> {
        val evaluations = listOf("e1", "e2").map { evaluation.copy(id = it) } + evaluation.copy(id = "e3", rubricId = "r3")
        val stray = grade.copy(evaluationId = "e3", criterionId = "c9")
        val all = listOf(stray) + grades
        val rubricRow = base?.let { known(rubricKey, hash = ContentHash.of(it), base = SyncBase.of(it)) } ?: known(rubricKey, base = "{")
        val transaction = ReadingTransaction(
            pending = all.map { it.key } + listOfNotNull(rubricKey.takeIf { isRubricPending }),
            present = all + evaluations + listOfNotNull(local),
            damaged = setOfNotNull(rubricKey.takeIf { local == null }),
            known = evaluations.flatMap { listOf(known(it.key), known(rosterRow.copy(evaluationId = it.id).key)) } +
                known(ana.key) + rubricRow,
            failedKeys = setOfNotNull(rubricKey.takeIf { isRubricFailed }),
        )
        val sent = keysOf(sut.build(transaction, scope))
        assertEquals(emptyList(), transaction.dropped, "a waiting grade stays pending")
        assertTrue(stray.key in sent, "a rubric without a change holds nothing back")
        return grades.filter { it.key in sent }
    }

    @Test
    fun a_grade_on_a_new_criterion_waits_for_its_rubric_and_one_on_an_old_criterion_does_not() = runTest {
        val local = rubric("New", split)
        assertEquals(listOf(gradeOnNew, gradeOnOld), gradesSent(local, isRubricPending = true), "in the same batch")
        assertEquals(listOf(gradeOnOld), gradesSent(local, isRubricFailed = true))
        val apart = BatchScope(leftOut = setOf(rubricKey))
        assertEquals(listOf(gradeOnOld), gradesSent(local, isRubricPending = true, scope = apart), "a refused batch was split")
    }

    @Test
    fun without_a_readable_version_of_the_server_every_grade_waits() = runTest {
        assertEquals(emptyList(), gradesSent(rubric("New", split), base = null, isRubricFailed = true))
    }

    /** Such as one saved as it was, or one that only got a new name. */
    @Test
    fun a_rubric_without_a_change_holds_no_grade_back() = runTest {
        val local = rubric("New", split)
        assertEquals(listOf(gradeOnNew, gradeOnOld), gradesSent(local), "no entry: the server's copy may still arrive")
        assertEquals(listOf(gradeOnNew, gradeOnOld), gradesSent(local, base = local, isRubricFailed = true), "an entry without a change")
        val renamedOnly = rubric("Renamed", oldCriterion)
        assertEquals(listOf(gradeOnOld), gradesSent(renamedOnly, isRubricFailed = true, grades = listOf(gradeOnOld)))
    }

    @Test
    fun a_damaged_rubric_that_was_changed_holds_a_new_grade_back() = runTest {
        assertEquals(listOf(gradeOnOld), gradesSent(local = null, isRubricFailed = true))
        assertEquals(listOf(gradeOnNew, gradeOnOld), gradesSent(local = null))
    }
}
