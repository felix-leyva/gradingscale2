package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RubricStoreMigrationTest {

    private val migrated = RubricStoreMigration.migrate(LegacyClassesFixture.legacyData)

    @Test
    fun migrate_groups_classes_by_trimmed_case_insensitive_name_oldest_first() {
        assertEquals(LegacyClassesFixture.expectedClasses, migrated.classes)
        assertEquals(
            LegacyClassesFixture.expectedClassIdByEvaluation,
            migrated.evaluations.associate { it.id to it.classId },
        )
        assertEquals(RubricStoreData.CURRENT_VERSION, migrated.schemaVersion)
    }

    @Test
    fun migrate_blank_groups_get_their_own_class_each() {
        val blankClasses = migrated.classes.filter { it.name.isEmpty() }
        assertEquals(listOf("class-e3", "class-e4"), blankClasses.map { it.id })
    }

    @Test
    fun migrate_two_annas_stay_two_students_and_kth_matches_kth() {
        assertEquals(LegacyClassesFixture.expectedStudents, migrated.students)
        val roster = LegacyClassesFixture.rosterIds(migrated)
        // e2's single Anna is the class's first Anna; e6's three Annas are the first, the second and a new third one.
        assertEquals("e1/s1", roster.getValue("e2").first())
        assertEquals(listOf("e1/s1", "e1/s3", "e6/w3"), roster.getValue("e6").take(3))
    }

    @Test
    fun migrate_keeps_every_grade_with_global_ids() {
        assertEquals(LegacyClassesFixture.expectedGrades, migrated.criterionGrades.sortedWith(LegacyClassesFixture.gradeOrder))
    }

    @Test
    fun migrate_fills_roster_with_class_members_as_not_started() {
        assertEquals(LegacyClassesFixture.expectedRosters, LegacyClassesFixture.rosterIds(migrated))
        assertTrue(migrated.evaluations.flatMap { it.roster }.none { it.leftClass })
        assertEquals(20, migrated.evaluations.sumOf { it.roster.size })
    }

    @Test
    fun migrate_clears_legacy_fields_and_keeps_evaluation_details() {
        migrated.evaluations.forEach { evaluation ->
            assertEquals("", evaluation.groupName)
            assertTrue(evaluation.students.isEmpty())
            assertEquals(LegacyClassesFixture.RUBRIC_ID, evaluation.rubricId)
            assertEquals("N${evaluation.id}", evaluation.name)
        }
        assertEquals(LegacyClassesFixture.legacyData.rubrics, migrated.rubrics)
    }

    @Test
    fun migrate_is_idempotent_and_returns_same_instance_when_current() {
        assertSame(migrated, RubricStoreMigration.migrate(migrated))
        val empty = RubricStoreData()
        assertSame(empty, RubricStoreMigration.migrate(empty))
        val emptyLegacy = RubricStoreData(schemaVersion = 1)
        assertSame(emptyLegacy, RubricStoreMigration.migrate(emptyLegacy))
    }

    @Test
    fun v2_shaped_snapshot_labelled_v1_keeps_rosters() {
        val labelledV1 = migrated.copy(schemaVersion = 1)
        assertSame(labelledV1, RubricStoreMigration.migrate(labelledV1))
    }

    @Test
    fun legacy_grade_of_a_student_missing_from_its_roster_is_dropped_like_the_sql_join() {
        val dangling = LegacyClassesFixture.legacyData.copy(
            criterionGrades = LegacyClassesFixture.legacyData.criterionGrades.add(CriterionGrade("e5", "ghost", "c1", "x")),
        )
        val result = RubricStoreMigration.migrate(dangling)
        assertEquals(LegacyClassesFixture.expectedGrades, result.criterionGrades.sortedWith(LegacyClassesFixture.gradeOrder))
    }

    @Test
    fun web_migration_merges_group_names_with_unicode_rules() {
        // OQ-6 A: unlike SQLite's ASCII LOWER and space-only TRIM, the web store folds "Ü" and trims a tab.
        val legacy = RubricStoreData(
            evaluations = persistentListOf(
                StoredEvaluation("a", "r1", "A", groupName = "Übung"),
                StoredEvaluation("b", "r1", "B", groupName = "übung"),
                StoredEvaluation("c", "r1", "C", groupName = "9b"),
                StoredEvaluation("d", "r1", "D", groupName = "\t9b"),
                StoredEvaluation("e", "r1", "E", groupName = "\t"),
            ),
        )
        val result = RubricStoreMigration.migrate(legacy)
        assertEquals(listOf("class-a", "class-a", "class-c", "class-c", "class-e"), result.evaluations.map { it.classId })
        assertEquals(listOf("Übung", "9b", ""), result.classes.map { it.name })
    }

    @Test
    fun mixed_snapshot_migrates_only_legacy_evaluation() {
        val v2Grade = CriterionGrade("v2-eval", "anna-id", "c1", "kept")
        val mixed = RubricStoreData(
            rubrics = persistentListOf(LegacyClassesFixture.rubric),
            students = persistentListOf(Student("ben-id", "Ben"), Student("anna-id", "Anna")),
            classes = persistentListOf(
                SchoolClass("class-other", "9c", studentIds = persistentListOf("ben-id")),
                SchoolClass("class-v2", "9b", studentIds = persistentListOf("ben-id", "anna-id")),
            ),
            evaluations = persistentListOf(
                StoredEvaluation(
                    id = "v2-eval",
                    rubricId = "r1",
                    name = "V2",
                    classId = "class-v2",
                    roster = persistentListOf(StoredRosterEntry("ben-id"), StoredRosterEntry("anna-id")),
                ),
                StoredEvaluation(
                    id = "old",
                    rubricId = "r1",
                    name = "Old",
                    groupName = " 9B ",
                    students = persistentListOf(Student("o1", "Anna"), Student("o2", "Dana")),
                ),
                StoredEvaluation("quiz", "r1", "Quiz", groupName = "Q", students = persistentListOf(Student("q1", "Eva"))),
            ),
            criterionGrades = persistentListOf(v2Grade, CriterionGrade("old", "o1", "c1", "old-anna")),
        )

        val result = RubricStoreMigration.migrate(mixed)

        assertEquals(
            listOf(
                SchoolClass("class-other", "9c", studentIds = persistentListOf("ben-id")),
                SchoolClass("class-v2", "9b", studentIds = persistentListOf("ben-id", "anna-id", "old/o2")),
                SchoolClass("class-quiz", "Q", studentIds = persistentListOf("quiz/q1")),
            ),
            result.classes,
        )
        assertEquals(
            mapOf(
                "v2-eval" to listOf("ben-id", "anna-id", "old/o2"),
                "old" to listOf("anna-id", "old/o2", "ben-id"),
                "quiz" to listOf("quiz/q1"),
            ),
            LegacyClassesFixture.rosterIds(result),
        )
        assertEquals(listOf(v2Grade, CriterionGrade("old", "anna-id", "c1", "old-anna")), result.criterionGrades)
        assertEquals(listOf("ben-id", "anna-id", "old/o2", "quiz/q1"), result.students.map { it.id })
    }
}
