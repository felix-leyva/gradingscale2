package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A pull that takes levels away from a rubric while grades are on them. */
class LevelsGoneNoticeTest {
    private val essay = SyncRowSamples.rubric
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val good = CustomLevel("l1", "Good", 0.5)
    private val basic = CustomLevel("l2", "Basic", 0.0)
    private val gradeA = key(SyncCollectionType.Grades, "g1a")
    private val gradeB = key(SyncCollectionType.Grades, "g1b")

    /** A third grade, so that the scale stays readable when both others are deleted. */
    private val third = SyncItem.Grade("g1c", "3", 0.2, scaleId = "g1", sortKey = 10)
    private val bensTalk = SyncItem.CriterionGrade("e2", "ben", "d1", "g1b")

    private val oneOfTalk = "levels rubrics~r2 (Talk): 1"
    private val oneOfEssay = "levels rubrics~r1 (Essay): 1"

    private fun SyncItem.Rubric.on(scaleId: String) = copy(rubric = rubric.copy(gradeScaleId = scaleId, descriptors = persistentListOf()))

    private fun SyncItem.Rubric.with(mode: LevelMode) = copy(rubric = rubric.copy(levelMode = mode, descriptors = persistentListOf()))

    private fun SyncItem.Rubric.withLevels(vararg levels: CustomLevel) = with(LevelMode.Custom(persistentListOf(*levels)))

    private suspend fun PullTestDevice.pullOf(vararg items: SyncItem, rev: Long = 4) {
        account.put(items.toList(), rev)
        assertPull()
    }

    private suspend fun PullTestDevice.okToAll() = world.notices.markSeen(
        world.notices.observe().first().filterIsInstance<SyncNotice.LevelsGone>().map { it.id }.toSet(),
    ).assertWritten()

    private suspend fun PullTestDevice.storedKeys() = world.driver.value("SELECT body FROM sync_notice WHERE kind = 'LEVELS_GONE'")

    private val PullTestDevice.hasPutANotice get() = world.driver.writes.any { "INTO sync_notice" in it }

    // A pulled change of the scale

    @Test
    fun another_scale_tells_the_rubric_with_lost_grades_and_no_other_once() = syncedTest {
        val unused = SyncItem.Rubric(
            SyncRowSamples.rubric2.copy(id = "r0", name = "Unused", criteria = persistentListOf(Criterion("z1", "Z", 1.0))),
            sortKey = 1,
        ).on("g1")
        pullOf(unused, rev = 1)
        account.batch {
            put(unused.on("g0"), rev = 4)
            put(talk.on("g0"), rev = 4)
        }
        assertPull()
        assertEquals(listOf(oneOfTalk), notices())
        val stored = storedNotices()
        assertTrue(stored.single().endsWith(" laptop"), "$stored")

        assertPull(isNews = false)
        pullOf(talk.on("g0"), rev = 5)
        assertEquals(stored, storedNotices())
        assertEquals(listOf(oneOfTalk), notices())
    }

    // Other changes of the levels

    @Test
    fun a_removed_custom_level_counts_the_grades_that_have_no_exact_percent() = syncedTest {
        pullOf(essay.withLevels(good))
        assertEquals(listOf(oneOfEssay), notices())
    }

    @Test
    fun another_level_mode_takes_all_levels() = syncedTest {
        account.batch {
            put(essay.with(LevelMode.OnePerGrade), rev = 4)
            put(talk.withLevels(good), rev = 4)
        }
        assertPull()
        assertEquals(setOf(oneOfEssay, oneOfTalk), notices().toSet())
    }

    @Test
    fun a_merge_with_the_scale_of_the_server_tells_both() = syncedTest {
        edit(talk.copy(rubric = talk.rubric.copy(name = "Here")))
        pullOf(talk.on("g0"))
        val told = notices()
        assertTrue(told.first().startsWith("combined rubrics~r2 (Here)"), "$told")
        assertEquals("levels rubrics~r2 (Here): 1", told.last())
        assertEquals(2, told.size)
    }

    @Test
    fun a_merge_that_keeps_the_scale_of_this_device_tells_no_lost_level() = syncedTest {
        edit(talk.on("g0"))
        pullOf(talk.on("g9"))
        assertEquals(1, notices().size)
        assertTrue(notices().single().startsWith("combined rubrics~r2"), "${notices()}")
    }

    @Test
    fun a_deleted_grade_of_the_scale_counts_only_the_grades_on_it() = listOf(false, true).forEach { hasCopy ->
        syncedTest {
            if (hasCopy) {
                val scale = world.inStore { localRows.gradeScale("g1") }.getOrNull()!!
                edit(talk.copy(rubric = talk.rubric.copy(deletedScaleLevels = Levels.copyOf(scale))))
                world.inStore { changes.drop(talk.key) }
            }
            edit(bensTalk)
            account.delete(gradeA, rev = 4)
            assertPull()
            assertEquals(listOf(oneOfTalk), notices(), "with a copy: $hasCopy")
        }
    }

    // Pages

    @Test
    fun a_new_scale_may_come_pages_after_its_rubric() = syncedTest {
        leaveOverlap()
        account.put(talk.on("g9"), rev = 4)
        account.put(SyncItem.Student("x1", "Filler", sortKey = 30), rev = 1)
        account.put(SyncItem.GradeScale("g9", "New", 10.0, sortKey = 50), rev = 1)
        account.put(SyncItem.Grade("g9a", "A", 0.5, scaleId = "g9", sortKey = 50), rev = 1)
        var betweenPages: List<String>? = null
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 2) betweenPages = notices() }
        assertTrue(pull(transport = transport).isRight())
        assertEquals(emptyList(), betweenPages)
        assertEquals(listOf(oneOfTalk), notices())
    }

    @Test
    fun a_grade_chosen_again_on_a_later_page_takes_the_entry_away() = syncedTest {
        leaveOverlap()
        account.put(talk.on("g0"), rev = 4)
        account.put(SyncItem.Student("x1", "Filler", sortKey = 30), rev = 1)
        account.put(SyncItem.CriterionGrade("e2", ADA, "d1", "g0a"), rev = 4)
        var betweenPages: List<String>? = null
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 2) betweenPages = notices() }
        assertTrue(pull(transport = transport).isRight())
        assertEquals(listOf(oneOfTalk), betweenPages)
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_grade_chosen_again_by_a_later_pull_takes_the_entry_away() = syncedTest {
        pullOf(talk.on("g0"))
        pullOf(SyncItem.CriterionGrade("e2", ADA, "d1", "g0a"))
        assertEquals(emptyList(), storedNotices())
    }

    // Nothing is told that did not happen

    @Test
    fun a_new_name_after_ok_renews_nothing() = syncedTest {
        pullOf(talk.on("g0"))
        okToAll()
        pullOf(talk.on("g0").let { it.copy(rubric = it.rubric.copy(name = "Renamed")) }, rev = 5)
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun changes_that_remove_no_level_write_no_notice() = syncedTest {
        account.batch {
            put(SyncItem.Grade("g1a", "1+", 0.9, scaleId = "g1", sortKey = 8), rev = 4)
            put(third, rev = 1)
            put(talk.on("g1").let { it.copy(rubric = it.rubric.copy(id = "r9", criteria = persistentListOf(Criterion("z", "Z", 1.0)))) }, 1)
            put(essay.copy(rubric = essay.rubric.copy(name = "Renamed")), rev = 4)
        }
        assertPull()
        assertFalse(hasPutANotice)
    }

    @Test
    fun the_teachers_own_deletion_of_a_grade_is_not_told() = syncedTest {
        world.inStore { rowWriter.delete(gradeA) }
        account.delete(gradeA, rev = 4)
        assertPull()
        assertFalse(hasPutANotice)
    }

    @Test
    fun a_rubric_that_is_refused_leaves_no_notice() = listOf("UPDATE rubric", "INTO sync_notice").forEach { failing ->
        syncedTest {
            account.put(talk.on("g0"), rev = 4)
            world.driver.failOn = failing
            assertPull()
            assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(talk.key)], failing)
            assertEquals(emptyList(), storedNotices(), failing)

            world.driver.failOn = null
            assertPull()
            assertEquals(listOf(oneOfTalk), notices(), failing)
        }
    }

    // Two removals

    @Test
    fun removals_add_up_while_unseen() = syncedTest {
        pullOf(third, rev = 1)
        edit(bensTalk)
        account.delete(gradeA, rev = 4)
        assertPull()
        account.delete(gradeB, rev = 4)
        assertPull()
        assertEquals(listOf("levels rubrics~r2 (Talk): 2"), notices())
        assertTrue(storedNotices().single().endsWith(" laptop"))
    }

    @Test
    fun removals_of_two_devices_name_none() = syncedTest {
        pullOf(third, rev = 1)
        account.delete(gradeA, rev = 4)
        assertPull()
        account.delete(gradeB, rev = 4, by = "tablet")
        assertPull()
        assertTrue(storedNotices().single().endsWith(" null"), "${storedNotices()}")
    }

    @Test
    fun a_removal_whose_level_is_back_does_not_count_for_the_device() = syncedTest {
        pullOf(third, rev = 1)
        edit(bensTalk)
        account.delete(gradeA, rev = 4)
        assertPull()
        account.batch {
            put(SyncRowSamples.grade, rev = 5)
            delete(gradeB, rev = 4, by = "tablet")
        }
        assertPull()
        assertEquals(listOf(oneOfTalk), notices())
        assertTrue(storedNotices().single().endsWith(" tablet"), "${storedNotices()}")
    }

    @Test
    fun after_ok_only_the_new_removal_is_told() = syncedTest {
        pullOf(third, rev = 1)
        edit(bensTalk)
        account.delete(gradeA, rev = 4)
        assertPull()
        okToAll()
        account.delete(gradeB, rev = 4)
        assertPull()
        assertEquals(listOf(oneOfTalk), notices())
    }

    @Test
    fun a_level_that_is_back_leaves_the_notice_with_the_next_removal() = syncedTest {
        edit(SyncItem.CriterionGrade("e3", ADA, "c2", "l1"))
        pullOf(essay.withLevels(good))
        pullOf(essay.withLevels(basic), rev = 5)
        assertEquals(listOf(oneOfEssay), notices())
        assertTrue("\"levelKeys\":[\"l1\"]" in storedKeys()!!, storedKeys())
    }

    // The count

    @Test
    fun the_count_is_that_of_the_calculator() = syncedTest {
        // Another rubric, a readable grade and a damaged one
        edit(SyncItem.CriterionGrade("e2", "ben", "d1", "l2"))
        edit(SyncItem.CriterionGrade("e3", ADA, "c2", "l2"))
        edit(SyncItem.CriterionGrade("e3", "ben", "c2", "l2", exactPercent = 2.0))
        pullOf(essay.withLevels(good))
        // On a criterion that is no leaf. Only now, or writing the rubric would set it aside
        world.driver.sql("INSERT INTO criterion_grade VALUES ('e1', '$ADA', 'c1', 'l2', NULL)")

        val expected = gradesWithoutValue()
        assertEquals(2, expected)
        assertEquals(listOf("levels rubrics~r1 (Essay): $expected"), notices())
    }

    private suspend fun PullTestDevice.gradesWithoutValue(): Int {
        val rubric = world.inStore { ((localRows.read(essay.key) as LocalRow.Present).item as SyncItem.Rubric).rubric }
        val scale = world.inStore { localRows.gradeScale("g1") }.getOrNull()!!
        val grades = world.driver.rows("SELECT * FROM criterion_grade WHERE evaluation_id IN ('e1', 'e3')").map {
            CriterionGrade(
                it["evaluation_id"]!!,
                it["student_id"]!!,
                it["criterion_id"]!!,
                it["level_key"]!!,
                it["exact_percent"]?.toDouble(),
            )
        }
        return grades.groupBy { it.evaluationId to it.studentId }.values.sumOf { ofPupil ->
            val graded = ofPupil.map { it.criterionId }.toSet()
            RubricCalculator.calculate(rubric, scale, ofPupil.toImmutableList()).mainCriteria
                .flatMap { it.leaves }
                .count { it.criterionId in graded && it.value == null && !it.isDamaged }
        }
    }

    // No hidden notice outlives a pull

    private val levels = listOf("L1" to 0.75, "L2" to 0.5, "L3" to 0.25, "L4" to 0.0).map { (id, start) -> CustomLevel(id, id, start) }
    private val quiz = SyncItem.Rubric(
        SyncRowSamples.rubric2.copy(
            id = "r9",
            name = "Quiz",
            levelMode = LevelMode.Custom(levels.toPersistentList()),
            criteria = persistentListOf(Criterion("f1", "All", 1.0)),
            descriptors = persistentListOf(),
        ),
        sortKey = 1,
    )
    private val quizWithoutLast = quiz.withLevels(*levels.dropLast(1).toTypedArray())

    @Test
    fun a_level_nobody_graded_leaves_nothing_that_could_name_a_later_removal_here() = syncedTest {
        pullOf(quiz, rev = 1)
        pullOf(quizWithoutLast)
        assertEquals(emptyList(), storedNotices())

        edit(quiz)
        edit(SyncItem.Evaluation("e9", "r9", "Quiz", "k1", sortKey = 30), SyncItem.RosterRow("e9", "ben", 0, leftClass = false))
        edit(SyncItem.CriterionGrade("e9", "ben", "f1", "L4"))
        edit(quizWithoutLast)
        assertPull(isNews = false)
        assertEquals(emptyList(), notices())
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_level_that_a_pull_brought_back_is_not_told_when_it_is_removed_here() = syncedTest {
        pullOf(essay.withLevels(good))
        pullOf(essay.withLevels(good, basic), rev = 5)
        assertEquals(emptyList(), storedNotices())

        edit(essay.withLevels(good))
        assertEquals(emptyList(), notices())
    }

    @Test
    fun keys_that_are_back_are_dropped_under_the_same_id() = syncedTest {
        edit(SyncItem.CriterionGrade("e3", ADA, "c2", "l1"))
        val others = arrayOf(CustomLevel("m1", "Top", 0.5), CustomLevel("m2", "Low", 0.0))
        pullOf(essay.withLevels(*others))
        val stored = storedNotices()

        pullOf(essay.withLevels(others.first(), CustomLevel("l2", "Basic", 0.2), others.last()), rev = 5)
        assertEquals(stored, storedNotices())
        assertTrue("\"levelKeys\":[\"l1\"]" in storedKeys()!!, storedKeys())
        assertEquals(listOf(oneOfEssay), notices())
    }

    @Test
    fun a_notice_waits_for_a_scale_that_is_not_stored() = syncedTest {
        pullOf(talk.on("g9"))
        assertEquals(1, storedNotices().size)
        assertEquals(emptyList(), notices())

        account.put(SyncItem.GradeScale("g9", "New", 10.0, sortKey = 50), rev = 1)
        pullOf(SyncItem.Grade("g9a", "A", 0.5, scaleId = "g9", sortKey = 50), rev = 1)
        assertEquals(listOf(oneOfTalk), notices())
    }

    @Test
    fun a_notice_with_grades_stays_through_other_pulls_and_while_its_rubric_is_damaged() = syncedTest {
        pullOf(talk.on("g0"))
        val stored = storedNotices()
        pullOf(SyncItem.Student("eve", "Eve", sortKey = 20), rev = 1)
        assertEquals(stored, storedNotices())

        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r2'")
        assertPull(isNews = false)
        assertEquals(stored, storedNotices())
    }

    @Test
    fun the_notice_of_a_rubric_that_was_deleted_here_goes_with_the_next_pull() = syncedTest {
        pullOf(talk.on("g0"))
        world.daos.deleteRubricWithEvaluations("r2").assertWritten()
        assertPull(isNews = false)
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_body_that_cannot_be_read_stops_nothing() = syncedTest {
        pullOf(talk.on("g0"))
        world.driver.sql("UPDATE sync_notice SET body = '{'")
        assertPull(isNews = false)
        assertEquals(1, storedNotices().size)
    }

    @Test
    fun a_settle_that_fails_keeps_the_page_and_the_next_pull_settles() = syncedTest {
        pullOf(talk.on("g0"))
        edit(SyncItem.CriterionGrade("e2", ADA, "d1", "g0a"))
        val eve = SyncItem.Student("eve", "Eve", sortKey = 20)
        account.put(eve, rev = 1)
        world.driver.failOn = "DELETE FROM sync_notice"
        assertPull()
        val after = snapshot()
        assertEquals(ContentHash.of(eve), after[row(eve.key)])
        assertEquals("${account.now}", after["cursor"])
        assertEquals(1, storedNotices().size)

        world.driver.failOn = null
        assertPull(isNews = false)
        assertEquals(emptyList(), storedNotices())
    }

    // A known limit

    /** The scale was changed here, so no pull removes a key when grades on the old one arrive. */
    @Test
    fun grades_on_old_keys_that_arrive_after_a_change_here_are_not_told() = syncedTest {
        edit(talk.on("g0"))
        pullOf(SyncItem.CriterionGrade("e2", "ben", "d1", "g1a"))
        assertEquals(emptyList(), storedNotices())
    }
}
