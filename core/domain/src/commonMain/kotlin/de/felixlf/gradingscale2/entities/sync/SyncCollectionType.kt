package de.felixlf.gradingscale2.entities.sync

/**
 * The synced collections, one per table row kind (a rubric with its criteria, levels and descriptors is one).
 * The order is parent-first, the order batches are sent in. [keySize] is the number of ids in a row key, [schema]
 * the `s` this app writes. [wireName] is on the server for good: never rename one.
 */
enum class SyncCollectionType(
    val wireName: String,
    val keySize: Int,
    val schema: Int,
) {
    GradeScales("gradeScales", keySize = 1, schema = 1),
    Grades("grades", keySize = 1, schema = 1),
    Rubrics("rubrics", keySize = 1, schema = 1),
    Classes("classes", keySize = 1, schema = 1),
    Students("students", keySize = 1, schema = 1),
    ClassMembers("classMembers", keySize = 2, schema = 1),
    Evaluations("evaluations", keySize = 1, schema = 1),
    RosterRows("rosterRows", keySize = 2, schema = 1),
    CriterionGrades("criterionGrades", keySize = 3, schema = 1),
}
