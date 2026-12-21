package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Classes and their membership. Every membership change syncs the rosters in the same transaction (§5.5). */
interface SchoolClassDao {
    /** Archived classes included; hiding them is a use-case concern (§5.2). */
    fun getAllClasses(): Flow<ImmutableList<SchoolClass>>

    fun getClassById(id: String): Flow<SchoolClass?>

    /**
     * Inserts or updates name/archived and makes the membership exactly studentIds, so one roster-sync path covers
     * adds and removals: an added student joins every evaluation of the class (or loses leftClass), a removed one
     * keeps a leftClass row only where they have grades. None for blank/duplicate ids or an unknown student; nothing
     * is written then.
     */
    suspend fun upsertClass(schoolClass: SchoolClass): Option<Unit> = upsertClass(schoolClass, emptyList())

    /**
     * Same, but first inserts [newStudents] in the same transaction, so "add new names" creates either all students
     * with their membership or nothing. Every new id must also be in studentIds and must not exist yet (an existing id
     * → None, nothing written; renames go through StudentDao.upsertStudents).
     */
    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit>

    /** Refused (None) while any evaluation uses the class (§5.2: archive instead); its students stay stored. */
    suspend fun deleteClass(classId: String): Option<Unit>
}
