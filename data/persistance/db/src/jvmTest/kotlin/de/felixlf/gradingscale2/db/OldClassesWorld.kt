package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.store.LegacyClassesFixture

/** The rows of [LegacyClassesFixture] in their old (per-evaluation) shape, for the tables of schema 4. */
internal object OldClassesWorld {
    suspend fun store(driver: SqlDriver) {
        driver.execute(
            null,
            "INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r1', 'Oral', 'de', 'ONE_PER_GRADE')",
            0,
        ).await()
        driver.execute(
            null,
            "INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('c1', 'r1', 'One', 0.5, 0), ('c2', 'r1', 'Two', 0.5, 1)",
            0,
        ).await()
        LegacyClassesFixture.evaluations.forEach { legacy ->
            driver.execute(null, "INSERT INTO evaluation (id, rubric_id, name, group_name) VALUES (?, 'r1', ?, ?)", 3) {
                bindString(0, legacy.id)
                bindString(1, "N${legacy.id}")
                bindString(2, legacy.groupName)
            }.await()
            legacy.students.forEachIndexed { position, student ->
                driver.execute(null, "INSERT INTO evaluation_student (evaluation_id, student_id, name, position) VALUES (?, ?, ?, ?)", 4) {
                    bindString(0, legacy.id)
                    bindString(1, student.id)
                    bindString(2, student.name)
                    bindLong(3, position.toLong())
                }.await()
            }
        }
        LegacyClassesFixture.legacyGrades.forEach { grade ->
            driver.execute(
                null,
                "INSERT INTO criterion_grade (evaluation_id, student_id, criterion_id, level_key) VALUES (?, ?, ?, ?)",
                4,
            ) {
                bindString(0, grade.evaluationId)
                bindString(1, grade.studentId)
                bindString(2, grade.criterionId)
                bindString(3, grade.levelKey)
            }.await()
        }
    }
}
