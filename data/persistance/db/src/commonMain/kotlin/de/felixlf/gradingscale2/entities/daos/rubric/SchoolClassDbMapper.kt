package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Folds the class ⟕ membership join rows (ordered by class, then position) into SchoolClass values. */
internal class SchoolClassDbMapper {
    fun fromClassRows(rows: List<ClassMemberRow>): ImmutableList<SchoolClass> =
        rows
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

    fun fromClassByIdRows(rows: List<ClassMemberRow>): SchoolClass? = fromClassRows(rows).firstOrNull()

    private companion object {
        const val ARCHIVED = 1L
    }
}
