package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.setAside
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What becomes of the grades on the old rubric "Essay" when another device puts the evaluation e1 on "Talk" (#427). */
class RubricChangeTest {
    private val essay = SyncRowSamples.rubric
    private val exam = SyncRowSamples.evaluation
    private val moved = exam.copy(rubricId = "r2")

    /** The other evaluation on the old rubric: its grade is none of the lost ones. */
    private val term = key(SyncCollectionType.Evaluations, "e3")
    private val movedTerm = SyncItem.Evaluation("e3", "r2", "Term 2", "k2", sortKey = 13)
    private val gradeOfTerm = key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b")

    private val facts = SyncRowSamples.criterionGrade
    private val style = SyncItem.CriterionGrade("e1", ADA, "c2", "l2")
    private val factsOfBen = SyncItem.CriterionGrade("e1", "ben", "c1a", "l2", exactPercent = 0.1)
    private val oldGrades = listOf(facts, style, factsOfBen)

    /** On the new rubric. */
    private val voice = SyncItem.CriterionGrade("e1", "ben", "d1", "g1a", exactPercent = 0.9)

    private val factsListed = "Ada, Exam: r1 Essay, Facts Good 0.75, All facts"
    private val styleListed = "Ada, Exam: r1 Essay, Style Basic 0.245, Plain"
    private val factsOfBenListed = "Ben, Exam: r1 Essay, Facts Basic 0.1, null"
    private val allListed = setOf(factsListed, styleListed, factsOfBenListed)

    private suspend fun PullTestDevice.listed(): Set<String> = world.inStore { setAsideGrades.all() }.map {
        with(it) { "$studentName, $evaluationName: $rubricId $rubricName, $criterionName $levelName $percent, $levelText" }
    }.toSet()

    /** One notice for each rubric, whatever is in it. */
    private suspend fun PullTestDevice.listedRubrics(): List<String> =
        notices().filter { it.startsWith("aside ") }.map { it.removePrefix("aside rubrics~").substringBefore(":") }

    private suspend fun PullTestDevice.push() = assertEquals(PushResult.Done, world.worker().push())

    private suspend fun PullTestDevice.assertRests() {
        val before = world.driver.dump()
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump())
    }

    private suspend fun PullTestDevice.fail(key: RowKey) = world.inStore { changes.settle(key, SyncableStatus.FAILED, "REFUSED") }

    private suspend fun PullTestDevice.pullOf(vararg items: SyncItem, more: ServerAccount.() -> Unit = {}) {
        account.batch {
            items.forEach { put(it, rev = 4) }
            more()
        }
        assertPull()
    }

    private suspend fun PullTestDevice.pullRefusing(statement: String) {
        world.driver.onWrite = { _, sql -> if (statement in sql) error("disk full") }
        pull()
        world.driver.onWrite = { _, _ -> }
    }

    private fun PullTestDevice.isDeletedOnServer(key: RowKey) = "deletedAt" in account.row(key)

    // Which grades are listed

    @Test
    fun clean_grades_that_nobody_knew_are_set_aside_with_the_names_of_the_old_rubric() = syncedTest {
        pullOf(moved)
        val after = snapshot()
        assertEquals(allListed, listed())
        assertEquals(listOf("r1"), listedRubrics())
        assertEquals(ContentHash.of(moved), after[row(exam.key)])
        assertEquals(alive(moved, 4), after[known(exam.key)])
        oldGrades.forEach {
            assertFalse(row(it.key) in after, "${it.key}")
            assertEquals(PENDING, after[entry(it.key)], "nobody else would delete ${it.key}")
        }
        assertTrue(row(gradeOfTerm) in after, "its evaluation did not move")
        assertFalse(entry(gradeOfTerm) in after)
        assertRests()

        push()
        oldGrades.forEach { assertTrue(isDeletedOnServer(it.key), "${it.key}") }
        assertFalse(isDeletedOnServer(gradeOfTerm))
        assertTrue(pull().isRight())
        assertEquals(allListed, listed())
        assertRests()
    }

    @Test
    fun unsent_grades_are_set_aside_with_what_the_teacher_gave_last() = listOf(false, true).forEach { isFailed ->
        syncedTest {
            val unknownToServer = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.55)
            edit(facts.copy(levelKey = "l2", exactPercent = 0.2), unknownToServer)
            if (isFailed) listOf(facts, unknownToServer).forEach { fail(it.key) }
            pullOf(moved)
            val last = setOf("Ada, Exam: r1 Essay, Facts Basic 0.2, null", "Ben, Exam: r1 Essay, Style Good 0.55, null")
            assertEquals(last + styleListed + factsOfBenListed, listed())
            assertEquals(PENDING, snapshot()[entry(facts.key)])
            assertFalse(entry(unknownToServer.key) in snapshot(), "the server never had it")
            assertRests()
        }
    }

    @Test
    fun grades_that_the_other_device_deleted_with_the_change_are_listed_only_if_unsent() = syncedTest {
        edit(facts.copy(exactPercent = 0.8))
        pullOf(moved) { listOf(style, facts).forEach { delete(it.key, rev = 4) } }
        assertEquals(setOf("Ada, Exam: r1 Essay, Facts Good 0.8, All facts", factsOfBenListed), listed())
        listOf(style, facts).forEach { assertFalse(entry(it.key) in snapshot(), "${it.key}") }
        assertRests()
    }

    @Test
    fun a_pupil_deleted_in_the_same_pull_takes_the_grades_along() = syncedTest {
        val ben = key(SyncCollectionType.Students, "ben")
        edit(factsOfBen.copy(exactPercent = 0.3))
        pullOf(moved) { delete(ben, rev = 4) }
        assertEquals(setOf(factsListed, styleListed), listed())
        assertTrue(snapshot().getValue(entry(factsOfBen.key)).startsWith(discardedBy(ben)))
        assertTrue(notices().any { it == "deleted students~ben (Ben, null): 1 grades, 0 other" }, "${notices()}")
    }

    @Test
    fun a_criterion_that_the_old_rubric_lost_in_the_same_pull_lists_each_grade_once() = syncedTest {
        val withoutStyle = essay.rubric.copy(
            criteria = persistentListOf(essay.rubric.criteria.first().copy(weight = 1.0)),
            descriptors = persistentListOf(essay.rubric.descriptors.first()),
        )
        pullOf(essay.copy(rubric = withoutStyle), moved)
        assertEquals(allListed, listed())
        assertEquals(3, world.inStore { setAsideGrades.all() }.size)
        assertEquals(listOf("r1"), listedRubrics())
        assertRests()
    }

    /** As development data can have it: sync left the grades of a rubric before that. */
    @Test
    fun grades_on_two_old_rubrics_give_two_notices() = syncedTest {
        pullOf(SyncRowSamples.debate)
        world.inStore { state.setCapture(false) }
        world.driver.sql("INSERT INTO criterion_grade VALUES ('e1', 'ben', 'n2', 'm1', 0.7)")
        world.inStore { state.setCapture(true) }
        pullOf(moved)
        assertEquals(allListed + "Ben, Exam: r9 Debate, Voice Strong 0.7, null", listed())
        assertEquals(listOf("r1", "r9"), listedRubrics().sorted())
    }

    @Test
    fun without_another_rubric_no_grade_is_touched() = syncedTest {
        val renamed = exam.copy(name = "Final")
        val added = exam.copy(id = "e9", rubricId = "r2")
        val before = snapshot()
        val changed = changesOf { pullOf(renamed, added) }
        val rows = listOf(renamed, added).flatMap { listOf(row(it.key) to ContentHash.of(it), known(it.key) to alive(it, 4)) }
        assertEquals(rows.toMap().keys, changed.keys.filter { "evaluations" in it }.toSet())
        assertEquals(emptyList(), changed.keys.filter { "criterionGrades" in it || "rubrics" in it })
        assertEquals(before[row(facts.key)], snapshot()[row(facts.key)])
        assertEquals(emptySet(), listed())
    }

    @Test
    fun listed_grades_are_not_put_back_when_the_evaluation_returns_to_the_old_rubric() = syncedTest {
        pullOf(moved)
        account.put(exam, rev = 5)
        assertPull()
        assertEquals(allListed, listed())
        oldGrades.forEach { assertFalse(row(it.key) in snapshot(), "${it.key}") }
        assertRests()
    }

    /** The teacher sees it happen, so there is no list. */
    @Test
    fun a_change_of_rubric_on_this_device_lists_nothing() = syncedTest {
        assertTrue(world.daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r2", "Exam", "k1")).isSome())
        oldGrades.forEach { assertFalse(row(it.key) in snapshot(), "${it.key}") }
        assertEquals(emptySet(), listed())
        assertTrue(row(gradeOfTerm) in snapshot())
    }

    // Grades that arrive after the change

    @Test
    fun a_newer_version_is_listed_under_the_old_rubric() = listOf(true, false).forEach { isInSamePull ->
        syncedTest {
            if (!isInSamePull) pullOf(moved)
            pullOf(moved, style.copy(levelKey = "l1", exactPercent = 0.6))
            assertEquals(setOf(factsListed, factsOfBenListed, "Ada, Exam: r1 Essay, Style Good 0.6, null"), listed())
            assertEquals(listOf("r1"), listedRubrics())
            push()
            assertTrue(isDeletedOnServer(style.key))
            assertTrue(pull().isRight())
            assertRests()
        }
    }

    @Test
    fun a_newer_version_has_its_names_also_if_the_old_rubric_goes_in_the_same_pull() = syncedTest {
        pullOf(moved, movedTerm, style.copy(levelKey = "l1", exactPercent = 0.6)) { delete(essay.key, rev = 4, kept = essay) }
        assertFalse(row(essay.key) in snapshot())
        val listedNow = setOf(
            factsListed,
            factsOfBenListed,
            "Ada, Exam: r1 Essay, Style Good 0.6, null",
            "Ada, Term 2: r1 Essay, Order Good 0.9, null",
        )
        assertEquals(listedNow, listed())
        assertEquals(listOf("r1"), listedRubrics())
        assertRests()
    }

    /** No grade is lost by the change itself, so only the evaluation tells where the criterion was. */
    @Test
    fun a_grade_that_is_new_here_has_its_names_also_without_a_lost_one() = syncedTest {
        account.batch {
            oldGrades.forEach { delete(it.key, rev = 4) }
            delete(term, rev = 4)
        }
        assertPull()
        val new = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.55)
        account.batch {
            put(moved, rev = 4)
            put(new, rev = 1)
            delete(essay.key, rev = 4, kept = essay)
        }
        assertPull()
        assertFalse(row(essay.key) in snapshot())
        assertEquals(setOf("Ben, Exam: r1 Essay, Style Good 0.55, null"), listed())
        assertEquals(listOf("r1"), listedRubrics())
        assertEquals(PENDING, snapshot()[entry(new.key)])
        assertRests()
    }

    @Test
    fun a_newer_old_grade_is_listed_under_the_old_rubric_if_the_teacher_changed_it_here() = syncedTest {
        world.daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r2", "Exam", "k1"))
        pullOf(style.copy(levelKey = "l1", exactPercent = 0.6))
        assertEquals(setOf("Ada, Exam: r1 Essay, Style Good 0.6, null"), listed())
        assertEquals(PENDING, snapshot()[entry(exam.key)])
        push()
        assertEquals("rubrics~r2", account.row(exam.key).getValue("p1").jsonPrimitive.content)
        assertTrue(isDeletedOnServer(style.key))
    }

    @Test
    fun the_list_outlives_the_old_rubric() = listOf(true, false).forEach { isInSamePull ->
        syncedTest {
            pullOf(moved, movedTerm) { if (isInSamePull) delete(essay.key, rev = 4, kept = essay) }
            if (!isInSamePull) {
                delete(essay.key)
                push()
                assertTrue(pull().isRight())
            }
            assertFalse(row(essay.key) in snapshot())
            assertEquals(allListed + "Ada, Term 2: r1 Essay, Order Good 0.9, null", listed())
            assertEquals(listOf("r1"), listedRubrics())
            assertRests()
        }
    }

    // The evaluation has an unsent change here

    /** Renamed here; the other device moved it and graded it on the new rubric. */
    private suspend fun PullTestDevice.renamedWhileMoved(isFailed: Boolean) {
        edit(exam.copy(name = "Mine"))
        if (isFailed) fail(exam.key)
        account.batch {
            put(moved, rev = 4)
            oldGrades.forEach { delete(it.key, rev = 4) }
            put(voice, rev = 1)
        }
        assertPull()
        assertVoiceWaits()
    }

    private suspend fun PullTestDevice.assertVoiceWaits() {
        assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(voice.key)])
        assertFalse(entry(voice.key) in snapshot())
        assertFalse(isDeletedOnServer(voice.key))
        assertEquals(emptySet(), listed())
    }

    @Test
    fun a_grade_on_the_new_rubric_waits_for_the_rename_to_be_sent() = syncedTest {
        renamedWhileMoved(isFailed = false)
        push()
        assertVoiceWaits()
        assertTrue(pull().isRight())
        assertEquals(setOf("Ben, Mine: r2 Talk, Voice 1+ 0.9, Clear"), listed())
        assertEquals(listOf("r2"), listedRubrics())
        push()
        assertTrue(isDeletedOnServer(voice.key))
        assertTrue(pull().isRight())
        assertRests()
    }

    @Test
    fun a_grade_on_the_new_rubric_waits_as_long_as_the_rename_is_refused() = syncedTest {
        renamedWhileMoved(isFailed = true)
        repeat(2) {
            push()
            assertTrue(pull().isRight())
            assertVoiceWaits()
        }
        edit(moved)
        assertTrue(pull().isRight())
        assertEquals(ContentHash.of(voice), snapshot()[row(voice.key)])
        assertEquals(emptySet(), listed())
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    @Test
    fun the_grade_of_a_deleted_pupil_does_not_wait_for_the_evaluation() = syncedTest {
        delete(key(SyncCollectionType.Students, "ben"))
        push()
        leaveOverlap()
        edit(exam.copy(name = "Mine"))
        account.batch {
            put(moved, rev = 4)
            put(voice, rev = 1)
        }
        assertPull()
        assertEquals(PENDING, snapshot()[entry(voice.key)])
        assertEquals(emptySet(), listed())
        push()
        assertTrue(isDeletedOnServer(voice.key))
    }

    @Test
    fun the_grade_of_an_evaluation_deleted_here_goes_after_the_deletion_was_sent() = syncedTest {
        delete(exam.key)
        account.batch {
            put(moved, rev = 4)
            put(voice, rev = 1)
        }
        assertPull()
        assertVoiceWaits()
        push()
        assertTrue(pull().isRight())
        assertEquals(PENDING, snapshot()[entry(voice.key)])
        push()
        assertTrue(isDeletedOnServer(voice.key))
        assertEquals(emptySet(), listed())
    }

    // The evaluation has to wait

    @Test
    fun the_evaluation_waits_for_the_last_page_because_it_takes_grades_along() = listOf(false, true).forEach { isInterrupted ->
        syncedTest {
            leaveOverlap()
            account.put(moved, rev = 4)
            fillLastPage()
            account.delete(style.key, rev = 4)
            val before = snapshot()
            val afterFirstPage = if (isInterrupted) {
                pullFirstPageOnly()
                snapshot().also { assertPull() }
            } else {
                pullInPages()
            }
            assertEquals(waits(ParkReason.IN_USE, 4), afterFirstPage[parked(exam.key)])
            (oldGrades + exam).forEach { assertEquals(before[row(it.key)], afterFirstPage[row(it.key)], "${it.key}") }
            assertFalse(setAside(facts.key) in afterFirstPage)
            assertEquals(setOf(factsListed, factsOfBenListed), listed(), "the other device deleted the third")
            assertRests()
        }
    }

    /** The evaluation comes only after the tombstones, and without waiting the grade would end as a mere notice. */
    @Test
    fun the_tombstone_of_an_unsent_grade_waits_for_an_evaluation_on_a_deleted_rubric() = syncedTest {
        val debate = SyncRowSamples.debate
        pullOf(debate)
        delete(debate.key)
        push()
        leaveOverlap()
        edit(facts.copy(exactPercent = 0.8))
        account.batch {
            put(exam.copy(rubricId = "r9"), rev = 4)
            oldGrades.forEach { delete(it.key, rev = 4) }
        }
        assertPull()
        assertTrue(row(debate.key) in snapshot())
        assertEquals(setOf("Ada, Exam: r1 Essay, Facts Good 0.8, All facts"), listed())
        assertEquals(waits(ParkReason.IN_USE, 4), snapshot()[parked(facts.key)])
        listOf(style, factsOfBen).forEach { assertFalse(parked(it.key) in snapshot(), "clean: ${it.key}") }

        assertTrue(pull().isRight())
        assertFalse(parked(facts.key) in snapshot())
        assertFalse(entry(facts.key) in snapshot())
        assertRests()
    }

    @Test
    fun the_tombstone_of_an_unsent_grade_waits_for_an_evaluation_that_this_app_cannot_read() = syncedTest {
        edit(facts.copy(exactPercent = 0.8))
        account.batch {
            putRaw(ServerAccount.encoded(exam.key)) {
                val parents = mapOf("p1" to JsonPrimitive("rubrics~r2"), "p2" to JsonPrimitive("classes~k1"))
                JsonObject(ServerAccount.envelope(rev = 4, time = it) + parents + ("c" to JsonPrimitive("evaluations")))
            }
            oldGrades.forEach { delete(it.key, rev = 4) }
        }
        repeat(2) { assertTrue(pull().isRight()) }
        val waiting = snapshot()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), waiting[parked(exam.key)])
        assertEquals(waits(ParkReason.IN_USE, 4), waiting[parked(facts.key)])
        assertTrue(row(facts.key) in waiting)
        listOf(style, factsOfBen).forEach { assertFalse(row(it.key) in waiting, "clean: ${it.key}") }

        account.put(moved, rev = 5)
        assertPull()
        assertEquals(setOf("Ada, Exam: r1 Essay, Facts Good 0.8, All facts"), listed())
        assertTrue(pull().isRight())
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
        assertRests()
    }

    @Test
    fun the_tombstone_ends_as_a_notice_if_the_evaluation_only_has_a_new_name() = syncedTest {
        edit(facts.copy(exactPercent = 0.8))
        account.batch {
            put(exam.copy(name = "Final"), rev = 4)
            delete(facts.key, rev = 4)
        }
        pullRefusing("UPDATE evaluation SET")
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(exam.key)])
        assertEquals(waits(ParkReason.IN_USE, 4), snapshot()[parked(facts.key)])

        assertTrue(pull().isRight())
        val after = snapshot()
        assertFalse(row(facts.key) in after)
        assertEquals(discardedBy(facts.key), after[entry(facts.key)])
        assertEquals(1, notices().size)
        assertEquals(emptySet(), listed())
        listOf(style, factsOfBen).forEach { assertTrue(row(it.key) in after, "clean: ${it.key}") }
        assertRests()
    }

    // Refused writes

    @Test
    fun a_refused_evaluation_leaves_grades_entries_and_list_as_they_were() = syncedTest {
        edit(facts.copy(exactPercent = 0.8))
        val changed = changesOf {
            account.put(moved, rev = 4)
            pullRefusing("UPDATE evaluation SET")
        }
        assertEquals(mapOf(parked(exam.key) to waits(ParkReason.REFUSED, 4), "cursor" to "${account.now}"), changed)
        assertEquals(emptyList(), notices())
    }

    @Test
    fun each_write_can_fail_alone() {
        suspend fun PullTestDevice.prepare() {
            edit(facts.copy(exactPercent = 0.8))
            account.put(listOf(moved, movedTerm, style.copy(levelKey = "l1", exactPercent = 0.6)), rev = 4)
        }

        // Whether the content of the newer version is known depends on the pull that sets it aside; its tombstone is the same
        suspend fun PullTestDevice.outcome() = snapshot().mapValues { (name, state) ->
            if (name == known(style.key)) state.split(" ").take(2).joinToString(" ") else state
        }
        var undisturbed = emptyMap<String, String>()
        var listedThen = emptySet<String>()
        var writes = 0
        syncedTest {
            prepare()
            world.driver.writes.clear()
            assertPull()
            writes = world.driver.writes.size
            undisturbed = outcome()
            listedThen = listed()
            assertEquals(4, listedThen.size)
        }
        val undone = (0 until writes).count { place ->
            var isIncomplete = false
            syncedTest {
                prepare()
                world.driver.writes.clear()
                world.driver.onWrite = { index, sql -> if (index == place && !sql.startsWith("RELEASE")) error("disk full") }
                pull()
                world.driver.onWrite = { _, _ -> }
                isIncomplete = outcome() != undisturbed && outcome()["cursor"] == undisturbed["cursor"]
                assertTrue(pull().isRight())
                assertEquals(undisturbed, outcome(), "write $place")
                assertEquals(listedThen, listed(), "write $place")
            }
            isIncomplete
        }
        assertTrue(undone > 10, "$undone of $writes undid a single row")
    }
}
