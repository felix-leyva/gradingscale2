package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * With its names, because the criterion is gone and nobody can look it up later. Not a data class: toString() would print
 * them.
 */
class SetAsideGrade(
    val grade: SyncItem.CriterionGrade,
    val rubricId: String,
    /** Null if the stored rubric was damaged and the last version of the server is unknown; then the other names are null too. */
    val rubricName: String?,
    val evaluationName: String,
    val studentName: String,
    /** Null if this device never had the criterion or the level. */
    val criterionName: String?,
    val levelName: String?,
    /** The exact percentage, else that of the level. Null for a damaged one (`CriterionGrade.isDamaged`), which stays in [grade]. */
    val percent: Double?,
    /**
     * The descriptor which the teacher wrote for the level, as it was then: the screen of the grades shows it, and the
     * criterion can no longer be looked up. Null if none was written, never the level name in its place.
     */
    val levelText: String?,
)
