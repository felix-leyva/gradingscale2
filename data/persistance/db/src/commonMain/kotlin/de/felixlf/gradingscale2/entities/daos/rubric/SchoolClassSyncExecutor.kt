package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student

/**
 * Class writes shared by SchoolClassDaoImpl and the transitional evaluation DAO. Callers validate the structure first
 * and run these inside one transaction; a false result means "roll back", so a refused write leaves nothing behind.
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

    /** A leaving member keeps graded roster rows (leftClass) in the class's other evaluations. */
    suspend fun removeMember(classId: String, studentId: String) {
        classesQueries.deleteClassStudent(class_id = classId, student_id = studentId)
        rosterSync.removeFromClassEvaluations(classId, listOf(studentId))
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
        removedIds.forEach { studentId -> classesQueries.deleteClassStudent(class_id = schoolClass.id, student_id = studentId) }
        schoolClass.studentIds.forEachIndexed { index, studentId -> writePosition(schoolClass.id, studentId, index.toLong()) }
        rosterSync.removeFromClassEvaluations(schoolClass.id, removedIds)
        rosterSync.addToClassEvaluations(schoolClass.id, addedIds)
    }

    private suspend fun writePosition(classId: String, studentId: String, position: Long) {
        val updatedRows = classesQueries.updateClassStudentPosition(position = position, class_id = classId, student_id = studentId)
        if (updatedRows == 0L) classesQueries.insertClassStudent(class_id = classId, student_id = studentId, position = position)
    }
}
