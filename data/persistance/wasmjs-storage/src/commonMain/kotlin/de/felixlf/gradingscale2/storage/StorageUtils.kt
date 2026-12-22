package de.felixlf.gradingscale2.storage

/** Holds the storage [Keys], so that no two stores share one by accident. */
object StorageUtils {

    /**
     * Known storage keys used by the application.
     */
    object Keys {
        const val GRADE_SCALES = "grading_scale_grade_scales"
        const val WEIGHTED_GRADES = "grading_scale_weighted_grades"
        const val PREFERENCES = "grading_scale_preferences"
        const val RUBRICS = "grading_scale_rubrics"

        val all = listOf(GRADE_SCALES, WEIGHTED_GRADES, PREFERENCES, RUBRICS)
    }
}
