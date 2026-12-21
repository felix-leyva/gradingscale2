package de.felixlf.gradingscale2.entities.features.classes.students

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class AllStudentsUIState(
    val isLoading: Boolean,
    /** Filtered by [query] (trimmed, case-insensitive "contains", canvas allFiltered), A–Z from GetStudentsUseCase. */
    val rows: ImmutableList<StudentRowItem> = persistentListOf(),
    val query: String = "",
    val totalCount: Int = 0,
    val activeClassCount: Int = 0,
    /** null = nothing open: phone sheet closed, desktop panel shows its hint (OQ-9 A). */
    val selectedStudentId: String? = null,
    /** Details of [selectedStudentId]; null while they load (never the previous student's). */
    val selected: SelectedStudentState? = null,
) {
    val hasNoStudents: Boolean = totalCount == 0
    val hasNoMatch: Boolean = rows.isEmpty() && !hasNoStudents
    val filteredCount: Int = rows.size

    companion object {
        val Loading = AllStudentsUIState(isLoading = true)
    }
}
