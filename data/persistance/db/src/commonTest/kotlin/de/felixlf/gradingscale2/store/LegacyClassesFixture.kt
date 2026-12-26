package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Canonical pre-classes data shared by the upgrade suites of the web data and the JVM SQL migration suite (4.sqm), so
 * both upgrades are held to one expectation. Expected values were computed with the SQL prototype (FKs on and off agree).
 * Distractors on purpose: lowercase "anna" listed before the Annas (exact-name rule), " 9B " vs "9b" (trim + case),
 * two blank groups (never merged), an empty "Q" evaluation, and a later "9b" evaluation that creates a third Anna.
 */
internal object LegacyClassesFixture {
    /** One pre-classes evaluation; [students] are in roster order (old position = index). */
    data class LegacyEvaluation(val id: String, val groupName: String, val students: List<Student>)

    const val RUBRIC_ID = "r1"

    val rubric = Rubric(
        id = RUBRIC_ID,
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(Criterion("c1", "One", 0.5), Criterion("c2", "Two", 0.5)),
    )

    val evaluations = listOf(
        LegacyEvaluation("e1", "9b", listOf(Student("s0", "anna"), Student("s1", "Anna"), Student("s2", "Ben"), Student("s3", "Anna"))),
        LegacyEvaluation("e2", " 9B ", listOf(Student("t1", "Anna"), Student("t2", "Cem"))),
        LegacyEvaluation("e3", "", listOf(Student("u1", "Anna"))),
        LegacyEvaluation("e4", "", listOf(Student("v1", "Anna"))),
        LegacyEvaluation("e5", "Q", emptyList()),
        LegacyEvaluation("e6", "9b", listOf(Student("w1", "Anna"), Student("w2", "Anna"), Student("w3", "Anna"))),
    )

    /** Old (per-evaluation) student ids; every levelKey is unique so a lost or misplaced grade is visible. */
    val legacyGrades = listOf(
        "e1" to "s0" to "c1", "e1" to "s1" to "c1", "e1" to "s1" to "c2", "e1" to "s2" to "c1", "e1" to "s3" to "c1",
        "e2" to "t1" to "c1", "e2" to "t1" to "c2", "e2" to "t2" to "c1", "e3" to "u1" to "c1", "e6" to "w3" to "c1",
    ).map { (owner, criterionId) -> CriterionGrade(owner.first, owner.second, criterionId, owner.first + owner.second + criterionId) }

    val expectedClasses = listOf(
        SchoolClass("class-e1", "9b", studentIds = persistentListOf("e1/s0", "e1/s1", "e1/s2", "e1/s3", "e2/t2", "e6/w3")),
        SchoolClass("class-e3", "", studentIds = persistentListOf("e3/u1")),
        SchoolClass("class-e4", "", studentIds = persistentListOf("e4/v1")),
        SchoolClass("class-e5", "Q"),
    )

    val expectedStudents = listOf(
        Student("e1/s0", "anna"),
        Student("e1/s1", "Anna"),
        Student("e1/s2", "Ben"),
        Student("e1/s3", "Anna"),
        Student("e2/t2", "Cem"),
        Student("e3/u1", "Anna"),
        Student("e4/v1", "Anna"),
        Student("e6/w3", "Anna"),
    )

    val expectedClassIdByEvaluation = mapOf(
        "e1" to "class-e1",
        "e2" to "class-e1",
        "e3" to "class-e3",
        "e4" to "class-e4",
        "e5" to "class-e5",
        "e6" to "class-e1",
    )

    /** OQ-2 A: own migrated rows first (positions kept), then the other class members as "Not started". */
    val expectedRosters = mapOf(
        "e1" to listOf("e1/s0", "e1/s1", "e1/s2", "e1/s3", "e2/t2", "e6/w3"),
        "e2" to listOf("e1/s1", "e2/t2", "e1/s0", "e1/s2", "e1/s3", "e6/w3"),
        "e3" to listOf("e3/u1"),
        "e4" to listOf("e4/v1"),
        "e5" to emptyList(),
        "e6" to listOf("e1/s1", "e1/s3", "e6/w3", "e1/s0", "e1/s2", "e2/t2"),
    )

    /** Sorted like the SQL grade queries (evaluation, student, criterion). */
    val expectedGrades = listOf(
        CriterionGrade("e1", "e1/s0", "c1", "e1s0c1"),
        CriterionGrade("e1", "e1/s1", "c1", "e1s1c1"),
        CriterionGrade("e1", "e1/s1", "c2", "e1s1c2"),
        CriterionGrade("e1", "e1/s2", "c1", "e1s2c1"),
        CriterionGrade("e1", "e1/s3", "c1", "e1s3c1"),
        CriterionGrade("e2", "e1/s1", "c1", "e2t1c1"),
        CriterionGrade("e2", "e1/s1", "c2", "e2t1c2"),
        CriterionGrade("e2", "e2/t2", "c1", "e2t2c1"),
        CriterionGrade("e3", "e3/u1", "c1", "e3u1c1"),
        CriterionGrade("e6", "e6/w3", "c1", "e6w3c1"),
    )

    val gradeOrder = compareBy(CriterionGrade::evaluationId, CriterionGrade::studentId, CriterionGrade::criterionId)

    val legacyData = RubricStoreData(
        rubrics = persistentListOf(rubric),
        evaluations = evaluations.map { legacy ->
            StoredEvaluation(
                id = legacy.id,
                rubricId = RUBRIC_ID,
                name = "N${legacy.id}",
                groupName = legacy.groupName,
                students = legacy.students.toPersistentList(),
            )
        }.toPersistentList(),
        criterionGrades = legacyGrades.toPersistentList(),
    )

    fun rosterIds(data: RubricStoreData): Map<String, List<String>> =
        data.evaluations.associate { evaluation -> evaluation.id to evaluation.roster.map { it.studentId } }
}
