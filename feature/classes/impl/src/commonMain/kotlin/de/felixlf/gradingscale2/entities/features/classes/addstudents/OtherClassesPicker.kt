package de.felixlf.gradingscale2.entities.features.classes.addstudents

import kotlinx.collections.immutable.ImmutableList

/** The Other classes tab, ready to render. */
internal data class OtherClassesPicker(
    val query: String,
    /** "All classes" first, then every other class: active in stored A–Z order, archived last (spec §5.3.3). */
    val filters: ImmutableList<ClassFilterItem>,
    /** Visible candidates: non-members of the open class, in the chosen class, matching [query]; stored A–Z order. */
    val candidates: ImmutableList<CandidateItem>,
    /** Picks that are still addable (non-members that exist), visible or not: the button's N (OQ-5 A). */
    val selectedCount: Int,
    /** Null unless one class is chosen and it shows more than one candidate (canvas canSelectAll). */
    val selectAll: SelectAllItem?,
    /** "6 students already in 9b are not shown.": the open class's member count; the note is hidden at 0 (OQ-9 a). */
    val hiddenMemberCount: Int,
    val empty: OtherClassesEmpty?,
)
