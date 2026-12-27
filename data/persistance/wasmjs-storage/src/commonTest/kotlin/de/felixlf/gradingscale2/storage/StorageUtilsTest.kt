package de.felixlf.gradingscale2.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class StorageUtilsTest {
    /** Literal, because released versions wrote these keys. "Remove all data" deletes them, so no key of the preferences may be here. */
    @Test
    fun replacedKeys_are_the_old_documents_and_their_backups() {
        assertEquals(
            listOf(
                "grading_scale_grade_scales",
                "grading_scale_grade_scales_corrupt",
                "grading_scale_grade_scales_corrupt_2",
                "grading_scale_weighted_grades",
                "grading_scale_weighted_grades_corrupt",
                "grading_scale_weighted_grades_corrupt_2",
                "grading_scale_rubrics",
                "grading_scale_rubrics_corrupt",
                "grading_scale_rubrics_corrupt_2",
            ),
            StorageUtils.replacedKeys,
        )
    }
}
