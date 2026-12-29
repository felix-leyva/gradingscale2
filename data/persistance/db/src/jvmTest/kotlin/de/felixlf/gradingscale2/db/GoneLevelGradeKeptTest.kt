package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** A pull that takes a level away from a graded rubric leaves the grade stored, so that the teacher can choose again (#122). */
class GoneLevelGradeKeptTest {
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)

    /** Ada's grade on Talk has the level of a grade of g1 and no exact value. */
    private val grade = SyncItem.CriterionGrade("e2", SyncRowSamples.ADA, "d1", "g1a")

    @Test
    fun a_pulled_change_of_the_scale_keeps_the_grade() = syncedTest {
        val onOtherScale = talk.copy(rubric = talk.rubric.copy(gradeScaleId = "g0", descriptors = persistentListOf()))
        account.put(onOtherScale, rev = 4)

        assertPull()

        assertEquals(ContentHash.of(onOtherScale), snapshot()[row(talk.key)])
        assertEquals(ContentHash.of(grade), snapshot()[row(grade.key)])
        assertEquals(emptyList(), world.inStore { changes.pending() })
    }
}
