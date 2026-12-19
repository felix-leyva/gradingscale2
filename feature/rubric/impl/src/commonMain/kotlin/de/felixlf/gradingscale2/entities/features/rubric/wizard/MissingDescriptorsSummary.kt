package de.felixlf.gradingscale2.entities.features.rubric.wizard

import kotlinx.collections.immutable.ImmutableList

/**
 * Strings-free review text inputs, so the truncation rules are unit-tested; mapped to resources in WizardTexts.kt.
 * [isGradeMode] picks the "grade 5" wording over plain level names.
 */
internal data class MissingDescriptorsSummary(
    val totalEmpty: Int,
    val entries: ImmutableList<Entry>,
    val moreCriteriaCount: Int,
    val isGradeMode: Boolean,
) {
    /** [emptyLevelLabels] are level names when ≤ 3 cells are empty, else null and only [emptyCount] is shown. */
    data class Entry(
        val criterionName: String,
        val emptyLevelLabels: ImmutableList<String>?,
        val emptyCount: Int,
    )
}
