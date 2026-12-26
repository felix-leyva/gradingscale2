package de.felixlf.gradingscale2.webmigration

/**
 * The three localStorage documents. [listsAreRequired]: the rubric document's lists have defaults in the released app,
 * the other two documents cannot be written without their list.
 */
internal enum class LegacyStore(val listsAreRequired: Boolean) {
    GRADE_SCALES(listsAreRequired = true),
    WEIGHTED_GRADES(listsAreRequired = true),
    RUBRICS(listsAreRequired = false),
}
