package de.felixlf.gradingscale2.webmigration

import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf

/** Which rubrics got their criterion ids so far. */
internal data class LegacyCriterionOwnership(
    val rubricIds: PersistentSet<String> = persistentSetOf(),
    val criterionIds: PersistentSet<String> = persistentSetOf(),
) {
    /** All or nothing: a rubric with a taken, repeated or blank criterion id claims none. */
    fun claim(rubricId: String, ids: List<String>): LegacyCriterionOwnership {
        val usable = ids.none { it.isBlank() || it in criterionIds } && ids.size == ids.toSet().size
        return if (usable) LegacyCriterionOwnership(rubricIds.add(rubricId), criterionIds.addAll(ids)) else this
    }
}
