package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Classes and their membership. Every membership change syncs the rosters in the same transaction (§5.5).
 *
 * A stored class is edited with the commands [addMembers], [removeMembers], [renameClass] and [setClassArchived] (#114).
 * Each is one transaction and changes only what it names, so a change stored by others meanwhile (sync) stays. A command
 * is None for an unknown class, and one that changes nothing writes no row, because a written row counts as a local
 * change.
 */
interface SchoolClassDao {
    /** Archived classes included; hiding them is a use-case concern (§5.2). */
    fun getAllClasses(): Flow<ImmutableList<SchoolClass>>

    fun getClassById(id: String): Flow<SchoolClass?>

    /**
     * For creating a class only: inserts or updates name/archived and makes the membership exactly studentIds, so it
     * undoes changes made since the list was read. Edits of a stored class use the commands below, undo of a deletion
     * [restoreClass].
     * None for blank/duplicate ids or an unknown student; nothing is written then.
     */
    suspend fun upsertClass(schoolClass: SchoolClass): Option<Unit> = upsertClass(schoolClass, emptyList())

    /**
     * Same, but first inserts [newStudents] in the same transaction. Every new id must also be in studentIds and must not
     * exist yet (an existing id → None, nothing written; renames go through StudentDao.upsertStudents).
     */
    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit>

    /**
     * Undo of a deletion, in one transaction: None if the id exists again (nothing written), so a class that sync brought
     * back meanwhile keeps its members. Members that no longer exist are left out. None also for blank/duplicate ids.
     */
    suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit>

    /**
     * Appends those of [studentIds] that are not members yet, in this order, after inserting [newStudents], so "add new
     * names" creates either all students with their membership or nothing. Returns the appended ids. None (nothing
     * written) also for blank/duplicate ids, an unknown student, or a new student whose id exists or is not in
     * [studentIds].
     */
    suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>>

    /** Returns those of [studentIds] that were members. Their graded roster rows stay as leftClass. */
    suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>>

    /** Keeps the members and whether the class is archived. */
    suspend fun renameClass(classId: String, name: String): Option<Unit>

    /** Keeps the name and the members. */
    suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit>

    /** Refused (None) while any evaluation uses the class (§5.2: archive instead); its students stay stored. */
    suspend fun deleteClass(classId: String): Option<Unit>
}
