package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.emptyTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pull that deletes the grade scale of a rubric with evaluations. */
class ScaleGoneNoticeTest {
    private val ownLevels = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.5)))
    private val essay = SyncRowSamples.rubric
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val scale = key(SyncCollectionType.GradeScales, "g1")
    private val gradeA = key(SyncCollectionType.Grades, "g1a")
    private val gradeB = key(SyncCollectionType.Grades, "g1b")

    private val essayGone = "scale gone rubrics~r1 (Essay), locked: false"
    private val talkGone = "scale gone rubrics~r2 (Talk), locked: true"
    private val quizGone = "scale gone rubrics~r3 (Quiz), locked: false"

    /** "One per grade" like Talk, but nobody is graded yet. */
    private val quiz = rubric("r3", "Quiz", scaleId = "g1")
    private val quizEvaluation = arrayOf(
        SyncItem.Evaluation("e4", "r3", "Quiz 1", "k2", sortKey = 20),
        SyncItem.RosterRow("e4", ADA, position = 0, leftClass = false),
    )

    private fun rubric(id: String, name: String, scaleId: String) = SyncItem.Rubric(
        SyncRowSamples.rubric2.copy(
            id = id,
            name = name,
            gradeScaleId = scaleId,
            criteria = persistentListOf(Criterion("$id-all", "All", 1.0)),
            descriptors = persistentListOf(),
        ),
        sortKey = 1,
    )

    private fun SyncItem.Rubric.on(scaleId: String) = copy(rubric = rubric.copy(gradeScaleId = scaleId, descriptors = persistentListOf()))

    /** As the other device sends the deletion: the scale and its grades, at one time. */
    private fun ServerAccount.deleteScale(rev: Long = 4) = batch {
        delete(scale, rev)
        delete(gradeA, rev)
        delete(gradeB, rev)
    }

    private suspend fun PullTestDevice.pullOf(vararg items: SyncItem, rev: Long = 4) {
        account.put(items.toList(), rev)
        assertPull()
    }

    private suspend fun PullTestDevice.pullDeletion() {
        account.deleteScale()
        assertPull()
    }

    private suspend fun PullTestDevice.storedRubrics(): String? =
        world.driver.value("SELECT group_concat(subject) FROM (SELECT subject FROM sync_notice WHERE kind = 'SCALE_GONE' ORDER BY subject)")

    @Test
    fun a_deleted_scale_tells_each_rubric_on_it_that_has_evaluations_once() = syncedTest {
        val elsewhere = rubric("r0", "Elsewhere", scaleId = "g0")
        val unused = rubric("r0a", "Unused", scaleId = "g1")
        pullOf(elsewhere, unused, quiz, rev = 1)
        pullOf(
            SyncItem.Evaluation("e0", "r0", "Elsewhere 1", "k2", sortKey = 21),
            SyncItem.RosterRow("e0", ADA, position = 0, leftClass = false),
            *quizEvaluation,
            rev = 1,
        )

        pullDeletion()

        assertEquals(listOf(quizGone, talkGone, essayGone), notices())
        assertEquals("rubrics~r0a,rubrics~r1,rubrics~r2,rubrics~r3", storedRubrics())
        val stored = storedNotices()
        assertTrue(stored.all { it.endsWith(" laptop") }, "$stored")
        assertPull(isNews = false)
        assertEquals(stored, storedNotices())
    }

    @Test
    fun an_evaluation_pages_after_the_deletion_is_listed_after_the_last_page_only() = syncedTest {
        pullOf(quiz, rev = 1)
        leaveOverlap()
        account.deleteScale()
        account.put(SyncItem.Student("x1", "Filler", sortKey = 30), rev = 1)
        account.put(quizEvaluation.toList(), rev = 4)
        var betweenPages: List<String>? = null
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 2) betweenPages = notices() }

        assertTrue(pull(transport = transport).isRight())

        assertEquals(emptyList(), betweenPages)
        assertEquals(listOf(quizGone, talkGone, essayGone), notices())
    }

    // Nothing is told that another device did not do

    @Test
    fun the_teachers_own_deletion_is_not_told() = syncedTest {
        delete(scale)
        account.deleteScale()
        assertPull()
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun an_own_deletion_that_is_pulled_again_after_the_sync_state_was_lost_is_not_told() = syncedTest {
        delete(scale)
        account.deleteScale()
        world.driver.sql("DELETE FROM syncable")
        world.driver.sql("DELETE FROM sync_row")
        world.inStore { state.setCursor(0) }

        assertPull()

        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_first_download_with_a_deleted_scale_tells_nothing() = emptyTest {
        account.put(SyncRowSamples.all.filterNot { it.key in listOf(scale, gradeA, gradeB) }, rev = 3)
        account.deleteScale()

        assertPull()

        assertEquals("g1", world.driver.value("SELECT grade_scale_id FROM rubric WHERE id = 'r2'"))
        assertEquals("1", world.driver.value("SELECT COUNT(*) FROM evaluation WHERE rubric_id = 'r2'"))
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_damaged_scale_that_is_stored_is_told() = syncedTest {
        world.driver.sql("UPDATE grade_scale SET total_points = -1 WHERE id = 'g1'")
        // Or it would also end as a lost change
        world.inStore { changes.drop(scale) }
        pullDeletion()
        assertEquals(listOf(talkGone, essayGone), notices())
    }

    @Test
    fun a_rubric_that_moves_to_another_scale_in_the_same_pull_is_not_told() = syncedTest {
        account.batch {
            put(talk.on("g0"), rev = 4)
            deleteScale()
        }
        assertPull()
        assertEquals("rubrics~r1", storedRubrics())
    }

    @Test
    fun a_refused_deletion_leaves_no_notice() = listOf("DELETE FROM grade_scale", "INTO sync_notice").forEach { failing ->
        syncedTest {
            account.deleteScale()
            world.driver.failOn = failing
            assertPull()
            assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(scale)], failing)
            assertEquals(emptyList(), storedNotices(), failing)

            world.driver.failOn = null
            assertPull()
            assertEquals(listOf(talkGone, essayGone), notices(), failing)
        }
    }

    // The entry goes when it is no longer true

    @Test
    fun another_scale_chosen_here_takes_the_entry_away_and_the_next_pull_the_row() = syncedTest {
        pullDeletion()

        world.takeOver(listOf(essay.on("g0")))
        assertEquals(listOf(talkGone), notices())
        assertEquals("rubrics~r1,rubrics~r2", storedRubrics())

        assertPull(isNews = false)
        assertEquals("rubrics~r2", storedRubrics())
    }

    @Test
    fun another_scale_from_a_pull_takes_the_entry_away() = syncedTest {
        pullDeletion()
        pullOf(essay.on("g0"), rev = 5)
        assertEquals(listOf(talkGone), notices())
        assertEquals("rubrics~r2", storedRubrics())
    }

    @Test
    fun a_scale_that_is_stored_again_takes_the_entries_away() = syncedTest {
        pullDeletion()
        pullOf(SyncRowSamples.scale, SyncRowSamples.grade, rev = 5)
        assertEquals(emptyList(), notices())
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_rubric_that_is_deleted_here_takes_its_entry_and_row_away() = syncedTest {
        pullDeletion()

        world.daos.deleteRubricWithEvaluations("r1").assertWritten()
        assertEquals(listOf(talkGone), notices())

        assertPull(isNews = false)
        assertEquals("rubrics~r2", storedRubrics())
    }

    @Test
    fun a_rubric_without_an_evaluation_is_not_listed_but_its_row_stays() = syncedTest {
        pullDeletion()

        world.daos.evaluationDao.deleteEvaluation("e2").assertWritten()
        assertEquals(listOf(essayGone), notices())

        assertPull(isNews = false)
        assertEquals("rubrics~r1,rubrics~r2", storedRubrics())
    }

    @Test
    fun a_damaged_rubric_keeps_its_row() = syncedTest {
        pullDeletion()
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r2'")
        assertPull(isNews = false)
        assertEquals(listOf(essayGone), notices())
        assertEquals("rubrics~r1,rubrics~r2", storedRubrics())
    }

    @Test
    fun a_scale_back_on_an_early_page_is_not_listed_as_deleted_before_the_last_one() = syncedTest {
        pullDeletion()
        leaveOverlap()
        account.put(SyncRowSamples.scale, rev = 5)
        account.put(SyncRowSamples.grade, rev = 5)
        account.put(SyncItem.Student("x1", "Filler", sortKey = 30), rev = 1)
        account.put(SyncItem.Student("x2", "Filler", sortKey = 31), rev = 1)
        var between: List<String>? = null
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 2) between = notices() }
        assertTrue(pull(transport = transport).isRight())
        assertEquals(emptyList(), between)
    }

    @Test
    fun a_damaged_rubric_whose_scale_is_stored_again_loses_its_row() = syncedTest {
        pullDeletion()
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r2'")
        pullOf(SyncRowSamples.scale, SyncRowSamples.grade, rev = 5)
        assertEquals(null, storedRubrics())
    }

    @Test
    fun ok_removes_the_entry_and_nothing_else() = syncedTest {
        pullDeletion()
        val data = world.driver.dump() - "sync_notice"

        val ids = world.notices.observe().first().filterIsInstance<SyncNotice.ScaleGone>().map { it.id }.toSet()
        world.notices.markSeen(ids).assertWritten()

        assertEquals(emptyList(), storedNotices())
        assertEquals(data, world.driver.dump() - "sync_notice")
    }

    // Beside "levels gone"

    @Test
    fun a_scale_deleted_after_some_of_its_grades_hides_the_lost_levels() = syncedTest {
        val shorter = essay.copy(rubric = essay.rubric.copy(levelMode = ownLevels))
        pullOf(shorter)
        account.delete(gradeA, rev = 4)
        assertPull()
        assertEquals(listOf("levels rubrics~r2 (Talk): 1", "levels rubrics~r1 (Essay): 1"), notices())

        account.batch {
            delete(scale, rev = 4)
            delete(gradeB, rev = 4)
        }
        assertPull()
        assertEquals(listOf(talkGone, essayGone), notices())

        pullOf(shorter.on("g0"), rev = 5)
        assertEquals(listOf(talkGone, "levels rubrics~r1 (Essay): 1"), notices())
    }
}
