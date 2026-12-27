package de.felixlf.gradingscale2.sync

/** [cursor] is where the next page has to find this device. */
internal data class AppliedPage(
    val cursor: Long,
    val rows: List<RowResult>,
) {
    val isNews: Boolean = rows.any { it.isNews }
}
