package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.SqlDriver

/** A synced table: the collection its changes are booked under and the columns that key a row. */
private data class Synced(val table: String, val collection: String, val keys: List<String>)

private val synced = listOf(
    Synced("grade_scale", "gradeScales", listOf("id")),
    Synced("grade", "grades", listOf("uuid")),
    Synced("rubric", "rubrics", listOf("id")),
    Synced("criterion", "rubrics", listOf("rubric_id")),
    Synced("custom_level", "rubrics", listOf("rubric_id")),
    Synced("descriptor", "rubrics", listOf("rubric_id")),
    Synced("school_class", "classes", listOf("id")),
    Synced("student", "students", listOf("id")),
    Synced("class_student", "classMembers", listOf("class_id", "student_id")),
    Synced("evaluation", "evaluations", listOf("id")),
    Synced("evaluation_student", "rosterRows", listOf("evaluation_id", "student_id")),
    Synced("criterion_grade", "criterionGrades", listOf("evaluation_id", "student_id", "criterion_id")),
)

/** `syncable` and `sync_state` of architecture §10 and the triggers of §5.2, created at run time. */
suspend fun SqlDriver.createSyncTables() {
    run("DROP TABLE IF EXISTS syncable")
    run("DROP TABLE IF EXISTS sync_state")
    run(
        "CREATE TABLE syncable (id INTEGER PRIMARY KEY AUTOINCREMENT, collection TEXT NOT NULL, " +
            "k1 TEXT NOT NULL, k2 TEXT NOT NULL DEFAULT '', k3 TEXT NOT NULL DEFAULT '', status TEXT NOT NULL, " +
            "batch_id TEXT, sent_rev INTEGER, sent_hash TEXT, last_error TEXT, created_at INTEGER NOT NULL)",
    )
    run("CREATE INDEX idx_syncable_key ON syncable(collection, k1, k2, k3)")
    run("CREATE TABLE sync_state (only_row INTEGER PRIMARY KEY NOT NULL CHECK (only_row = 1), capture INTEGER NOT NULL DEFAULT 0)")
    run("INSERT INTO sync_state (only_row, capture) VALUES (1, 0)")
    synced.forEach { table -> listOf("insert", "update", "delete").forEach { createTrigger(table, it) } }
}

private suspend fun SqlDriver.createTrigger(synced: Synced, operation: String) {
    val name = "sync_${synced.table}_$operation"
    val row = if (operation == "delete") "old" else "new"
    val keys = List(3) { i -> synced.keys.getOrNull(i)?.let { "$row.$it" } ?: "''" }
    val sameKey = "collection = '${synced.collection}' AND k1 = ${keys[0]} AND k2 = ${keys[1]} AND k3 = ${keys[2]}"
    run("DROP TRIGGER IF EXISTS $name")
    run(
        """
        CREATE TRIGGER $name AFTER ${operation.uppercase()} ON ${synced.table}
        WHEN (SELECT capture FROM sync_state) = 1
        BEGIN
          UPDATE syncable SET status = 'PENDING' WHERE $sameKey AND status = 'FAILED';
          INSERT INTO syncable (collection, k1, k2, k3, status, created_at)
          SELECT '${synced.collection}', ${keys.joinToString()}, 'PENDING',
                 CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)
          WHERE NOT EXISTS (SELECT 1 FROM syncable WHERE $sameKey AND status = 'PENDING');
        END
        """.trimIndent(),
    )
}

suspend fun SqlDriver.capture(on: Boolean) = run("UPDATE sync_state SET capture = ${if (on) 1 else 0}")

/** The booked changes as `collection|k1|k2|k3|status`. */
suspend fun SqlDriver.booked(): List<String> =
    strings("SELECT collection || '|' || k1 || '|' || k2 || '|' || k3 || '|' || status FROM syncable ORDER BY 1")
