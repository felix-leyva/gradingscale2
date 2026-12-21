package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.SelectAllClassesWithMembers
import de.felixlf.gradingscale2.SelectClassByIdWithMembers
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Folds the class ⟕ membership join rows (ordered by class, then position) into SchoolClass values. */
internal class SchoolClassDbMapper {
    fun fromAllClassRows(rows: List<SelectAllClassesWithMembers>): ImmutableList<SchoolClass> =
        mapClassRows(rows) { row -> ClassMemberRow(row.class_id, row.class_name, row.archived, row.student_id) }

    fun fromClassByIdRows(rows: List<SelectClassByIdWithMembers>): SchoolClass? =
        mapClassRows(rows) { row -> ClassMemberRow(row.class_id, row.class_name, row.archived, row.student_id) }.firstOrNull()

    private fun <T> mapClassRows(rows: List<T>, transform: (T) -> ClassMemberRow): ImmutableList<SchoolClass> =
        rows
            .map(transform)
            .groupBy { it.classId }
            .values
            .map { group ->
                val first = group.first()
                SchoolClass(
                    id = first.classId,
                    name = first.className,
                    archived = first.archived == ARCHIVED,
                    studentIds = group.mapNotNull { it.studentId }.toPersistentList(),
                )
            }
            .toImmutableList()

    private companion object {
        const val ARCHIVED = 1L
    }
}
