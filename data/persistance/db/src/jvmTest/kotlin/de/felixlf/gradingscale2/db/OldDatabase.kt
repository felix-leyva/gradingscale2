package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.JdbcCursor
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database

/** Builds databases of earlier schema versions with plain SQL, and reads any table as it is stored. */
internal object OldDatabase {
    /** `Database.Schema` can only create the newest version, so version 1 is the DDL of release 1.0, and its migrations follow. */
    suspend fun create(version: Long, foreignKeys: Boolean = true): JdbcSqliteDriver {
        val driver = SqlClassesDaosFactory.inMemoryDriver(foreignKeys)
        driver.sql("CREATE TABLE grade_scale (id TEXT PRIMARY KEY NOT NULL, grade_scale_name TEXT NOT NULL)")
        driver.sql(
            "CREATE TABLE grade (uuid TEXT PRIMARY KEY NOT NULL, named_grade TEXT NOT NULL, percentage REAL NOT NULL, " +
                "scale_id TEXT NOT NULL, FOREIGN KEY (scale_id) REFERENCES grade_scale(id))",
        )
        driver.sql("CREATE TABLE weighted_grade (id TEXT PRIMARY KEY NOT NULL, percentage REAL NOT NULL, weight REAL NOT NULL)")
        if (version > 1L) Database.Schema.migrate(driver, 1, version).await()
        driver.sql("PRAGMA user_version = $version")
        return driver
    }

    suspend fun SqlDriver.sql(statement: String) {
        execute(null, statement, 0).await()
    }

    /** Version 1 had no total points: every scale had 10. */
    suspend fun SqlDriver.store(scales: List<StoredScale>) {
        val hasTotalPoints = rows("PRAGMA table_info(grade_scale)").any { it["name"] == "total_points" }
        scales.forEach { scale ->
            sql("INSERT INTO grade_scale (id, grade_scale_name) VALUES (${scale.id.quoted()}, ${scale.name.quoted()})")
            if (hasTotalPoints) sql("UPDATE grade_scale SET total_points = ${scale.totalPoints.literal()} WHERE id = ${scale.id.quoted()}")
            scale.grades.forEach {
                sql(
                    "INSERT INTO grade (uuid, named_grade, percentage, scale_id) " +
                        "VALUES (${it.uuid.quoted()}, ${it.name.quoted()}, ${it.percentage.literal()}, ${scale.id.quoted()})",
                )
            }
        }
    }

    suspend fun SqlDriver.storedScales(): List<StoredScale> {
        val grades = rows("SELECT * FROM grade ORDER BY rowid").groupBy { it["scale_id"] }
        return rows("SELECT * FROM grade_scale ORDER BY rowid").map { scale ->
            StoredScale(
                id = scale.getValue("id")!!,
                name = scale.getValue("grade_scale_name")!!,
                grades = grades[scale["id"]].orEmpty().map {
                    StoredGrade(it.getValue("uuid")!!, it.getValue("named_grade")!!, it.getValue("percentage")!!.storedDouble())
                },
                totalPoints = scale.getValue("total_points")!!.storedDouble(),
            )
        }
    }

    /** Every table with every column and its rowid, for comparisons that must not miss a change. */
    suspend fun SqlDriver.dump(): Map<String, List<Map<String, String?>>> =
        rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name")
            .map { it.getValue("name")!! }
            .associateWith { rows("SELECT rowid AS stored_rowid, * FROM $it ORDER BY rowid") }

    suspend fun SqlDriver.value(query: String): String? = rows(query).single().values.single()

    suspend fun SqlDriver.rows(query: String): List<Map<String, String?>> {
        val columns = columnsOf(query)
        return executeQuery(
            identifier = null,
            sql = query,
            // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
            mapper = { cursor ->
                val rows = generateSequence {
                    if (cursor.next().value) columns.withIndex().associate { (index, name) -> name to cursor.getString(index) } else null
                }
                QueryResult.Value(rows.toList())
            },
            parameters = 0,
        ).await()
    }

    private suspend fun SqlDriver.columnsOf(query: String): List<String> = executeQuery(
        identifier = null,
        sql = query,
        mapper = { cursor ->
            val metaData = (cursor as JdbcCursor).resultSet.metaData
            QueryResult.Value((1..metaData.columnCount).map { metaData.getColumnLabel(it) })
        },
        parameters = 0,
    ).await()

    private fun String.quoted(): String = "'${replace("'", "''")}'"

    private fun String.storedDouble(): Double = if (this == "Inf") Double.POSITIVE_INFINITY else toDouble()

    private fun Double.literal(): String = if (this == Double.POSITIVE_INFINITY) "9e999" else toString()
}
