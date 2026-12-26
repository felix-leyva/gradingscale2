package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.SqlDriver

/** One entry per key under `INSERT OR REPLACE`, a failed entry revived, and nothing while capture is off. */
suspend fun captureChecks(driver: SqlDriver): List<CheckResult> = with(driver) {
    capture(false)
    run("INSERT INTO grade_scale VALUES ('cap-scale', 'n', 10.0)")
    run("DELETE FROM syncable")
    capture(true)
    run("INSERT OR REPLACE INTO grade VALUES ('cap-grade', '1', 0.9, 'cap-scale')")
    run("INSERT OR REPLACE INTO grade VALUES ('cap-grade', '2', 0.8, 'cap-scale')")
    val replaced = booked()
    run("UPDATE syncable SET status = 'FAILED'")
    run("INSERT OR REPLACE INTO grade VALUES ('cap-grade', '3', 0.7, 'cap-scale')")
    val revived = booked()
    capture(false)
    run("DELETE FROM syncable")
    run("INSERT INTO grade VALUES ('cap-other', '1', 0.9, 'cap-scale')")
    run("UPDATE grade SET named_grade = '2' WHERE uuid = 'cap-other'")
    run("DELETE FROM grade WHERE uuid = 'cap-other'")
    val silent = booked()
    val expected = listOf("grades|cap-grade|||PENDING")
    listOf(
        CheckResult("INSERT OR REPLACE keeps one PENDING entry", replaced == expected, replaced.joinToString(" ")),
        CheckResult("a FAILED entry becomes PENDING again", revived == expected, revived.joinToString(" ")),
        CheckResult("capture = 0 records nothing", silent.isEmpty(), "${silent.size} entries"),
    )
}
