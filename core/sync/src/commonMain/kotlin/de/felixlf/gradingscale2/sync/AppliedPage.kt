package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RubricArrival
import kotlinx.collections.immutable.ImmutableList

/** [cursor] is where the next page has to find this device. */
internal data class AppliedPage(
    val cursor: Long,
    val rows: List<RowResult>,
    val rubricArrivals: ImmutableList<RubricArrival>,
) {
    val isNews: Boolean = rows.any { it.isNews }
}
