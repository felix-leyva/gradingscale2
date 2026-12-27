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

    /**
     * Every key that can hold what the app kept here before it used SQLite, with the copies of text it could not decode. The
     * preferences are not among them: the app still uses those.
     */
    val replacedKeys: List<String> = listOf(Keys.GRADE_SCALES, Keys.WEIGHTED_GRADES, Keys.RUBRICS)
        .flatMap { listOf(it, firstBackupKey(it), secondBackupKey(it)) }

    internal fun firstBackupKey(key: String) = "${key}_corrupt"

    internal fun secondBackupKey(key: String) = "${key}_corrupt_2"
}
