package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.toImmutableList

/** Which row a change of a synced table has to mark: written down here a second time, so that the triggers are not their own proof. */
internal enum class SyncedTable(val collection: SyncCollectionType, vararg keyColumns: String) {
    GRADE_SCALE(SyncCollectionType.GradeScales, "id"),
    GRADE(SyncCollectionType.Grades, "uuid"),
    RUBRIC(SyncCollectionType.Rubrics, "id"),
    CRITERION(SyncCollectionType.Rubrics, "rubric_id"),
    CUSTOM_LEVEL(SyncCollectionType.Rubrics, "rubric_id"),
    DESCRIPTOR(SyncCollectionType.Rubrics, "rubric_id"),
    SCHOOL_CLASS(SyncCollectionType.Classes, "id"),
    STUDENT(SyncCollectionType.Students, "id"),
    CLASS_STUDENT(SyncCollectionType.ClassMembers, "class_id", "student_id"),
    EVALUATION(SyncCollectionType.Evaluations, "id"),
    EVALUATION_STUDENT(SyncCollectionType.RosterRows, "evaluation_id", "student_id"),
    CRITERION_GRADE(SyncCollectionType.CriterionGrades, "evaluation_id", "student_id", "criterion_id"),
    ;

    val table: String = name.lowercase()
    private val keyColumns: List<String> = keyColumns.toList()

    fun keyOf(row: Map<String, String?>): RowKey =
        RowKey(collection, keyColumns.map { row.getValue(it)!! }.toImmutableList())

    fun markOf(row: Map<String, String?>): String =
        (listOf(collection.wireName) + keyColumns.map { row.getValue(it) }).joinToString("~")
}
