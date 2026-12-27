package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.School_class
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Class writes of SchoolClassDaoImpl, which validates the structure first and runs these inside one transaction; a
 * false or null result means "roll back", so a refused write leaves nothing behind.
 * Rows are updated, never replaced: REPLACE would delete first and cascade into memberships, rosters and grades.
 */
internal class SchoolClassSyncExecutor(
    private val classesQueries: ClassesQueries,
    private val rosterSync: RosterSyncSql,
) {
    suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Boolean {
        if (!insertNewStudents(newStudents)) return false
        if (!allStudentsExist(schoolClass.studentIds)) return false
        upsertClassRow(schoolClass)
        syncMembership(schoolClass)
        return true
    }

    /** False when the id exists again. The check is here so that it shares the transaction of the write. */
    suspend fun restoreClass(schoolClass: SchoolClass): Boolean {
        if (classExists(schoolClass.id)) return false
        val remainingIds = classesQueries.selectExistingStudentIds(schoolClass.studentIds).awaitAsList().toSet()
        val remaining = schoolClass.copy(studentIds = schoolClass.studentIds.removeAll { it !in remainingIds })
        return upsertClass(remaining, emptyList())
    }

    suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): ImmutableList<String>? {
        if (!classExists(classId) || !insertNewStudents(newStudents) || !allStudentsExist(studentIds)) return null
        val addedIds = studentIds - storedMemberIds(classId)
        addedIds.forEach { studentId -> classesQueries.appendClassStudent(classId = classId, studentId = studentId) }
        rosterSync.addToClassEvaluations(classId, addedIds)
        return addedIds.toImmutableList()
    }

    suspend fun removeMembers(classId: String, studentIds: Collection<String>): ImmutableList<String>? {
        if (!classExists(classId)) return null
        val removedIds = storedMemberIds(classId).filter { it in studentIds }
        removeMemberships(classId, removedIds)
        return removedIds.toImmutableList()
    }

    /** Null for an unknown class; no update when [change] leaves the stored row as it is. */
    suspend fun updateDetails(classId: String, change: (School_class) -> School_class): Unit? {
        val stored = classesQueries.selectClassById(classId).awaitAsOneOrNull() ?: return null
        val changed = change(stored)
        if (changed != stored) classesQueries.updateClass(name = changed.name, archived = changed.archived, id = classId)
        return Unit
    }

    private suspend fun classExists(classId: String): Boolean =
        classesQueries.selectClassById(classId).awaitAsOneOrNull() != null

    private suspend fun storedMemberIds(classId: String): Set<String> =
        classesQueries.selectClassMemberIds(classId).awaitAsList().toSet()

    private suspend fun removeMemberships(classId: String, studentIds: Collection<String>) {
        studentIds.forEach { studentId -> classesQueries.deleteClassStudent(class_id = classId, student_id = studentId) }
        rosterSync.removeFromClassEvaluations(classId, studentIds)
    }

    private suspend fun insertNewStudents(newStudents: Collection<Student>): Boolean {
        val newIds = newStudents.map { it.id }
        if (classesQueries.selectExistingStudentIds(newIds).awaitAsList().isNotEmpty()) return false
        newStudents.forEach { student -> classesQueries.insertStudent(id = student.id, name = student.name) }
        return true
    }

    private suspend fun allStudentsExist(studentIds: Collection<String>): Boolean =
        classesQueries.selectExistingStudentIds(studentIds).awaitAsList().size == studentIds.size

    private suspend fun upsertClassRow(schoolClass: SchoolClass) {
        val archived = if (schoolClass.archived) 1L else 0L
        val updatedRows = classesQueries.updateClass(name = schoolClass.name, archived = archived, id = schoolClass.id)
        if (updatedRows == 0L) classesQueries.insertClass(id = schoolClass.id, name = schoolClass.name, archived = archived)
    }

    private suspend fun syncMembership(schoolClass: SchoolClass) {
        val storedIds = classesQueries.selectClassMemberIds(schoolClass.id).awaitAsList()
        val removedIds = storedIds - schoolClass.studentIds.toSet()
        val addedIds = schoolClass.studentIds - storedIds.toSet()
        removeMemberships(schoolClass.id, removedIds)
        schoolClass.studentIds.forEachIndexed { index, studentId -> writePosition(schoolClass.id, studentId, index.toLong()) }
        rosterSync.addToClassEvaluations(schoolClass.id, addedIds)
    }

    private suspend fun writePosition(classId: String, studentId: String, position: Long) {
        val updatedRows = classesQueries.updateClassStudentPosition(position = position, class_id = classId, student_id = studentId)
        if (updatedRows == 0L) classesQueries.insertClassStudent(class_id = classId, student_id = studentId, position = position)
    }
}
