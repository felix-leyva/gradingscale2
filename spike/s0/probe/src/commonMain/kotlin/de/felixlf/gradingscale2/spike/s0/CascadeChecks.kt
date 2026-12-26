package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.SqlDriver

/** Do triggers fire for rows that only a cascade touches, at every level? */
suspend fun cascadeChecks(driver: SqlDriver): List<CheckResult> = listOf(
    driver.cascade("rubric", "DELETE FROM rubric WHERE id = 'r-rubric'") { p ->
        listOf(
            "criterionGrades|$p-e|$p-s1|$p-c2|PENDING",
            "criterionGrades|$p-e|$p-s2|$p-c2|PENDING",
            "evaluations|$p-e|||PENDING",
            "rosterRows|$p-e|$p-s1||PENDING",
            "rosterRows|$p-e|$p-s2||PENDING",
            "rubrics|$p-rubric|||PENDING",
        )
    },
    driver.cascade("student", "DELETE FROM student WHERE id = 's-s1'") { p ->
        listOf(
            "classMembers|$p-class|$p-s1||PENDING",
            "criterionGrades|$p-e|$p-s1|$p-c2|PENDING",
            "rosterRows|$p-e|$p-s1||PENDING",
            "students|$p-s1|||PENDING",
        )
    },
    driver.cascade("criterion parent", "DELETE FROM criterion WHERE id = 'c-c1'") { p ->
        listOf(
            "criterionGrades|$p-e|$p-s1|$p-c2|PENDING",
            "criterionGrades|$p-e|$p-s2|$p-c2|PENDING",
            "rubrics|$p-rubric|||PENDING",
        )
    },
    driver.cascade("grade scale", "DELETE FROM grade_scale WHERE id = 'g-scale'") { p ->
        listOf("gradeScales|$p-scale|||PENDING", "grades|$p-grade|||PENDING")
    },
)

/** Each delete gets rows of its own; the id prefix is the first letter of the statement's key. */
private suspend fun SqlDriver.cascade(name: String, delete: String, expected: (String) -> List<String>): CheckResult {
    val prefix = Regex("'(\\w)-").find(delete)!!.groupValues[1]
    capture(false)
    insertGraph(prefix)
    run("DELETE FROM syncable")
    capture(true)
    run(delete)
    capture(false)
    val booked = booked()
    return CheckResult("cascade from $name", booked == expected(prefix).sorted(), booked.joinToString(" "))
}

/** A scale, a rubric with a criterion tree, a class of two students and a graded evaluation. */
private suspend fun SqlDriver.insertGraph(p: String) {
    listOf(
        "INSERT INTO grade_scale VALUES ('$p-scale', 'n', 10.0)",
        "INSERT INTO grade VALUES ('$p-grade', '1', 0.9, '$p-scale')",
        "INSERT INTO rubric VALUES ('$p-rubric', 'n', NULL, '$p-scale', 'x', 0)",
        "INSERT INTO criterion VALUES ('$p-c1', '$p-rubric', NULL, 'n', 1.0, 0)",
        "INSERT INTO criterion VALUES ('$p-c2', '$p-rubric', '$p-c1', 'n', 1.0, 0)",
        "INSERT INTO custom_level VALUES ('$p-rubric', '$p-level', 'n', 0.5, 0)",
        "INSERT INTO descriptor VALUES ('$p-rubric', '$p-c2', '$p-level', 't')",
        "INSERT INTO school_class VALUES ('$p-class', 'n', 0)",
        "INSERT INTO student VALUES ('$p-s1', 'n')",
        "INSERT INTO student VALUES ('$p-s2', 'n')",
        "INSERT INTO class_student VALUES ('$p-class', '$p-s1', 0)",
        "INSERT INTO class_student VALUES ('$p-class', '$p-s2', 1)",
        "INSERT INTO evaluation VALUES ('$p-e', '$p-rubric', 'n', '$p-class')",
        "INSERT INTO evaluation_student VALUES ('$p-e', '$p-s1', 0, 0)",
        "INSERT INTO evaluation_student VALUES ('$p-e', '$p-s2', 1, 0)",
        "INSERT INTO criterion_grade VALUES ('$p-e', '$p-s1', '$p-c2', '$p-level', NULL)",
        "INSERT INTO criterion_grade VALUES ('$p-e', '$p-s2', '$p-c2', '$p-level', NULL)",
    ).forEach { run(it) }
}
