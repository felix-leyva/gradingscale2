package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.ReleasedGradeScales.oldUuid

/**
 * Rubrics and evaluations of a teacher on the built-in scales, in the shape of schema 4 or 5. The scale "3" was deleted.
 * Every place that can hold a grade uuid holds one, next to ids that must stay.
 */
internal object OldRubricWorld {
    const val DELETED_SCALE = 3
    val scales: List<StoredScale> = ReleasedGradeScales.old.filterNot { it.id == "$DELETED_SCALE" }

    suspend fun store(driver: SqlDriver, version: Long) {
        listOf(
            "('r-grades', 'Oral', '0', 'ONE_PER_GRADE')",
            "('r-custom', 'Essay', '6', 'CUSTOM')",
            "('r-deleted', 'Old exam', '$DELETED_SCALE', 'ONE_PER_GRADE')",
            "('r-kept', 'Deletion failed', '1', 'ONE_PER_GRADE')",
            "('r-damaged', 'Later mode', '9', 'LATER')",
            "('r-unknown', 'Lost', 'gone', 'ONE_PER_GRADE')",
        ).forEach { driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES $it") }
        listOf("r-grades", "r-custom", "r-deleted", "r-kept", "r-damaged", "r-unknown").forEach {
            driver.sql("INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('c-$it', '$it', 'C', 1.0, 0)")
        }
        scales.first().grades.forEach { descriptor(driver, "r-grades", it.uuid, "Text for ${it.name}") }
        descriptor(driver, "r-custom", "level-good", "Good text")
        descriptor(driver, "r-deleted", oldUuid(DELETED_SCALE, 1), "Text of a deleted scale")
        descriptor(driver, "r-kept", oldUuid(1, 2), "Thirteen")
        descriptor(driver, "r-damaged", oldUuid(9, 0), "Ten")
        level(driver, "r-custom", "level-good", 0.5, 0)
        level(driver, "r-custom", "level-basic", 0.0, 1)
        (0..5).forEach { level(driver, "r-deleted", oldUuid(DELETED_SCALE, it), 0.9 - it * 0.15, it) }
        (0..2).forEach { level(driver, "r-kept", oldUuid(1, it), 0.9 - it * 0.1, it) }
        if (version == 4L) storeEvaluationsBeforeClasses(driver) else storeEvaluations(driver)
    }

    private suspend fun storeEvaluationsBeforeClasses(driver: SqlDriver) {
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, group_name) VALUES ('e1', 'r-grades', 'Term 1', '9b')")
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, group_name) VALUES ('e2', 'r-custom', 'Term 2', '9b')")
        listOf("e1", "e2").forEach { evaluation ->
            driver.sql("INSERT INTO evaluation_student (evaluation_id, student_id, name, position) VALUES ('$evaluation', 's1', 'Ana', 0)")
            driver.sql("INSERT INTO evaluation_student (evaluation_id, student_id, name, position) VALUES ('$evaluation', 's2', 'Ben', 1)")
        }
        grades(driver, ana = "s1", ben = "s2")
    }

    private suspend fun storeEvaluations(driver: SqlDriver) {
        driver.sql("INSERT INTO school_class (id, name) VALUES ('class-e1', '9b')")
        driver.sql("INSERT INTO student (id, name) VALUES ('e1/s1', 'Ana'), ('e1/s2', 'Ben')")
        driver.sql("INSERT INTO class_student (class_id, student_id, position) VALUES ('class-e1', 'e1/s1', 0), ('class-e1', 'e1/s2', 1)")
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, class_id) VALUES ('e1', 'r-grades', 'Term 1', 'class-e1')")
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, class_id) VALUES ('e2', 'r-custom', 'Term 2', 'class-e1')")
        listOf("e1", "e2").forEach { evaluation ->
            driver.sql(
                "INSERT INTO evaluation_student (evaluation_id, student_id, position) " +
                    "VALUES ('$evaluation', 'e1/s1', 0), ('$evaluation', 'e1/s2', 1)",
            )
        }
        grades(driver, ana = "e1/s1", ben = "e1/s2")
    }

    /** Ben's first grade is damaged: its percentage is out of range. */
    private suspend fun grades(driver: SqlDriver, ana: String, ben: String) {
        listOf(
            "('e1', '$ana', 'c-r-grades', '${oldUuid(0, 1)}', NULL)",
            "('e1', '$ben', 'c-r-grades', '${oldUuid(0, 5)}', 1.5)",
            "('e2', '$ana', 'c-r-custom', 'level-basic', 0.25)",
            "('e2', '$ben', 'c-r-custom', 'level-good', NULL)",
        ).forEach {
            driver.sql("INSERT INTO criterion_grade (evaluation_id, student_id, criterion_id, level_key, exact_percent) VALUES $it")
        }
    }

    private suspend fun descriptor(driver: SqlDriver, rubric: String, levelKey: String, text: String) =
        driver.sql(
            "INSERT INTO descriptor (rubric_id, criterion_id, level_key, text) " +
                "VALUES ('$rubric', 'c-$rubric', '$levelKey', '$text')",
        )

    private suspend fun level(driver: SqlDriver, rubric: String, id: String, start: Double, position: Int) =
        driver.sql(
            "INSERT INTO custom_level (rubric_id, id, name, start_percent, position) " +
                "VALUES ('$rubric', '$id', 'L$position', $start, $position)",
        )
}
