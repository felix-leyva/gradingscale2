package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.broken
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.builtIn
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.g
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.member
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.scale
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The numbers of the question, and the device it names. */
class DataCountsTest {
    private val shippedContent = ExampleFixtures.content

    /** 1 rubric, 2 classes, 3 pupils, 4 evaluations, 5 own scales; and rows which count in none of them. */
    private val rows: List<Any> = listOf(
        rubric("r1", "s1"),
        (1..2).map { schoolClass("k$it") },
        (1..3).map { student("p$it") },
        (1..4).map { evaluation("e$it", "r1", "k1") },
        (1..5).map { scale("s$it", g("1", 0.0)) },
        builtIn(),
        member("k1", "p1"),
        roster("e1", "p1"),
        cell("e1", "p1", "r1-content", "s1-1"),
    )

    @Test
    fun what_the_teacher_made_is_counted_and_nothing_else() {
        val counts = DataCounts(rubrics = 1, classes = 2, students = 3, evaluations = 4, ownScales = 5)
        val tombstones = listOf(tombstone(key(SyncCollectionType.Students, "gone")))

        assertEquals(counts, OwnData.countsOf(local(rows), shippedContent))
        assertEquals(counts, OwnData.countsOf(account(rows, tombstones), shippedContent))
    }

    @Test
    fun a_damaged_rubric_counts_here() {
        val here = local(rubric("r", "s"), damaged = listOf(damaged("d", "s")))

        assertEquals(2, OwnData.countsOf(here, shippedContent).rubrics)
    }

    private fun rubricsHere(vararg rows: Any) = OwnData.countsOf(local(*rows), shippedContent).rubrics

    private fun rubricsThere(vararg rows: Any) = OwnData.countsOf(account(*rows), shippedContent).rubrics

    @Test
    fun the_untouched_example_counts_only_when_an_evaluation_uses_it() {
        val example = ExampleFixtures.english()
        val otherEvaluation = evaluation("e1", "r")
        val evaluation = evaluation("e2", ExampleFixtures.ID)

        listOf<(Array<Any>) -> Int>({ rubricsHere(*it) }, { rubricsThere(*it) }).forEach { rubrics ->
            assertEquals(0, rubrics(arrayOf(example)))
            assertEquals(1, rubrics(arrayOf(example, rubric("r", "s"), otherEvaluation)))
            assertEquals(2, rubrics(arrayOf(example, rubric("r", "s"), otherEvaluation, evaluation)))
        }
    }

    @Test
    fun an_example_that_nobody_can_read_counts() {
        assertEquals(1, OwnData.countsOf(local(damaged = listOf(damaged(ExampleFixtures.ID, "s"))), shippedContent).rubrics)
        assertEquals(1, rubricsThere(unreadable(ExampleFixtures.key)))
        assertEquals(1, rubricsThere(newer(ExampleFixtures.german())))
    }

    /** It may be one with this example. A class that nobody can read is no evaluation. */
    @Test
    fun the_example_of_an_account_counts_beside_an_evaluation_that_nobody_can_read() {
        val example = ExampleFixtures.german()

        assertEquals(0, rubricsThere(example, unreadable(key(SyncCollectionType.Classes, "k"))))
        assertEquals(1, rubricsThere(example, unreadable(key(SyncCollectionType.Evaluations, "e"))))
        assertEquals(1, rubricsThere(example, newer(evaluation("e", "r"))))
        val withUnnamedRow = account(example, broken = listOf(broken("nothing")))
        assertEquals(1, OwnData.countsOf(withUnnamedRow, shippedContent).rubrics)
    }

    @Test
    fun rows_of_the_account_that_nobody_can_read_count_in_their_collection() {
        fun row(collection: SyncCollectionType, id: String) = unreadable(key(collection, id))
        val theirs = account(
            row(SyncCollectionType.Rubrics, "r"),
            (1..2).map { row(SyncCollectionType.Classes, "k$it") },
            (1..3).map { row(SyncCollectionType.Students, "p$it") },
            (1..4).map { row(SyncCollectionType.Evaluations, "e$it") },
            (1..5).map { row(SyncCollectionType.GradeScales, "s$it") },
            row(SyncCollectionType.Grades, "g"),
            broken = listOf(broken("nothing")),
        )

        assertEquals(DataCounts(1, 2, 3, 4, 5), OwnData.countsOf(theirs, shippedContent))
        assertEquals(DataCounts(0, 0, 0, 0, 0), OwnData.countsOf(account(), shippedContent))
    }

    private fun device(id: String, lastSeen: Long) = AccountDevice(id, name = null, kind = null, lastSeen = lastSeen)

    @Test
    fun the_device_seen_last_is_named_but_never_this_one() {
        val devices = listOf(device("old", 1), device("new", 5), device("own", 9), device("middle", 3))

        assertEquals("new", lastSeenDevice(devices, ownDeviceId = "own")?.id)
        assertEquals("own", lastSeenDevice(devices, ownDeviceId = null)?.id)
    }

    @Test
    fun two_devices_seen_at_the_same_time_give_the_same_one_in_any_order() {
        val devices = listOf(device("a", 5), device("b", 5))

        assertEquals("b", lastSeenDevice(devices, null)?.id)
        assertEquals("b", lastSeenDevice(devices.reversed(), null)?.id)
    }

    @Test
    fun without_another_device_none_is_named() {
        assertNull(lastSeenDevice(emptyList(), null))
        assertNull(lastSeenDevice(listOf(device("own", 1)), "own"))
    }
}
