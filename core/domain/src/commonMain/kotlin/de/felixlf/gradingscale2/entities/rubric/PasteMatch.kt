package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The paste preview plus what "Add N students" sends; counts are stored so the summary line never re-derives them. */
data class PasteMatch(
    val rows: ImmutableList<PastedName>,
) {
    val nameCount: Int = rows.size
    val newCount: Int = rows.count { it is PastedName.New }
    val existingCount: Int = rows.count { it is PastedName.Existing }
    val skippedCount: Int = rows.count { it is PastedName.Skipped }

    /** The "Add N students" button is disabled at 0 (§5.6). */
    val addCount: Int = newCount + existingCount

    /** Input of AddClassMembersUseCase: row order, duplicates kept (two "Nina"s are two students). */
    val newNames: ImmutableList<String> = rows.filterIsInstance<PastedName.New>().map { it.name }.toImmutableList()

    val existingStudentIds: ImmutableList<String> =
        rows.filterIsInstance<PastedName.Existing>().map { it.student.student.id }.toImmutableList()
}
