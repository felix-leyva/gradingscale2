package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.captureTest
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scale
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleA
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleB
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

/** A restored scale never touches a stored one, whatever state that one is in. */
internal class RestoreGradeScaleSqlTest {
    /** Not best first, and with a tie: the order of the grades decides between two with the same limit. */
    private val restored = scale("scale-c", "n2" to 0.625, "n1" to 0.625, "n3" to 0.0)

    private suspend fun CaptureWorld.assertNothingWritten(expected: RestoreGradeScaleResult, write: suspend () -> RestoreGradeScaleResult) {
        val before = driver.dump()
        assertEquals(expected, write())
        assertEquals(before, driver.dump())
    }

    @Test
    fun the_scale_is_stored_last_with_its_ids_and_order() = captureTest {
        assertEquals(RestoreGradeScaleResult.Restored, scaleDao.restoreGradeScale(restored))

        assertEquals(listOf(scaleA, scaleB, restored), scaleDao.getGradeScales().first())
    }

    @Test
    fun a_stored_scale_id_is_taken() = captureTest {
        assertNothingWritten(RestoreGradeScaleResult.IdTaken) { scaleDao.restoreGradeScale(restored.copy(id = "scale-a")) }
    }

    /** Only the last grade is stored, so a check at the first insert would be too late. */
    @Test
    fun a_grade_id_of_another_scale_is_taken() = captureTest {
        assertNothingWritten(RestoreGradeScaleResult.IdTaken) {
            scaleDao.restoreGradeScale(scale("scale-c", "n1" to 0.5, "n2" to 0.4, "b1" to 0.0))
        }
    }

    @Test
    fun ids_of_a_damaged_scale_are_taken() = captureTest {
        driver.sql("UPDATE grade SET percentage = 7 WHERE uuid = 'a2'")
        assertEquals(listOf(scaleB), scaleDao.getGradeScales().first())

        assertNothingWritten(RestoreGradeScaleResult.IdTaken) { scaleDao.restoreGradeScale(restored.copy(id = "scale-a")) }
        assertNothingWritten(RestoreGradeScaleResult.IdTaken) { scaleDao.restoreGradeScale(scale("scale-c", "a1" to 0.5)) }
    }

    @Test
    fun a_write_that_fails_halfway_leaves_nothing() = captureTest {
        daos.rubricDao.upsertRubric(rubric("r7", "scale-c", copyOf("n1", "n2", "n3"))).assertWritten()
        listOf("INSERT INTO grade (", "DELETE FROM custom_level").forEach { statement ->
            driver.failOn = statement
            assertNothingWritten(RestoreGradeScaleResult.Failed) { scaleDao.restoreGradeScale(restored) }
        }
        driver.failOn = null
        assertEquals(RestoreGradeScaleResult.Restored, scaleDao.restoreGradeScale(restored))
    }

    private fun copyOf(vararg ids: String): PersistentList<CustomLevel> =
        persistentListOf<CustomLevel>().addAll(ids.map { CustomLevel(it, it, 0.5) })

    private fun rubric(id: String, scaleId: String, copy: PersistentList<CustomLevel>) =
        Rubric(id, id, gradeScaleId = scaleId, criteria = persistentListOf(Criterion("c-$id", "C", 1.0)), deletedScaleLevels = copy)

    /** An old copy would outlive later changes of the scale, and a next deletion by sync would keep it. */
    @Test
    fun only_copies_of_this_scale_are_dropped() = captureTest {
        val copied = rubric("r5", "scale-c", copyOf("n1", "n2", "n3"))
        val olderScale = rubric("r6", "scale-c", copyOf("n1", "old"))
        val otherScale = rubric("r7", "scale-d", copyOf("n1", "n2", "n3"))
        val stored = daos.rubricDao.getRubrics().first()
        listOf(copied, olderScale, otherScale).forEach { daos.rubricDao.upsertRubric(it).assertWritten() }
        // Own levels are in the same table and may even have the same ids.
        val ownLevels = CaptureWorld.rubric1.copy(gradeScaleId = "scale-c")
        daos.rubricDao.upsertRubric(ownLevels).assertWritten()

        scaleDao.restoreGradeScale(restored)

        assertEquals(
            listOf(ownLevels) + stored.drop(1) + listOf(copied.copy(deletedScaleLevels = persistentListOf()), olderScale, otherScale),
            daos.rubricDao.getRubrics().first(),
        )
    }
}
