package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import arrow.core.None
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.export.DataExportDaoImpl
import de.felixlf.gradingscale2.entities.features.export.DataExportJson
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DataExportSqlTest {

    private val exportedTables = listOf(
        "grade_scale",
        "grade",
        "weighted_grade",
        "rubric",
        "criterion",
        "custom_level",
        "descriptor",
        "share_origin",
        "school_class",
        "student",
        "class_student",
        "evaluation",
        "evaluation_student",
        "criterion_grade",
    )

    /** Bookkeeping, not teacher data. The web copy also makes `web_storage_migration`, which is not part of the schema. */
    private val excludedTables = setOf(
        "built_in_scales_created",
        "syncable",
        "sync_batch",
        "sync_row",
        "sync_parked",
        "sync_state",
        "sync_notice",
        "sync_device",
    )

    @Test
    fun the_export_holds_every_stored_value_of_every_exported_table() = withSeededDatabase { driver ->
        val tables = exportedDocument(driver).getValue("tables").jsonObject

        assertEquals(exportedTables, tables.keys.toList())
        exportedTables.forEach { table ->
            val stored = driver.storedRows(table)
            assertTrue(stored.isNotEmpty(), "$table is not seeded")
            assertEquals(canonical(stored), canonical(tables.getValue(table).jsonArray.map { it.jsonObject }), table)
        }
    }

    @Test
    fun damaged_rows_and_values_json_cannot_hold_are_in_the_file() = withSeededDatabase { driver ->
        val tables = exportedDocument(driver).getValue("tables").jsonObject
        fun column(table: String, column: String) = tables.getValue(table).jsonArray.map { it.jsonObject.getValue(column) }
        fun texts(table: String, column: String) = column(table, column).map { it.jsonPrimitive.content }

        assertEquals(listOf("s-damaged", "s-ok"), texts("grade_scale", "id"))
        assertEquals(listOf("r-damaged", "r-draft", "r-ok"), texts("rubric", "id"))
        assertEquals(listOf(JsonPrimitive("Infinity"), JsonPrimitive(0.5)), column("weighted_grade", "weight"))
        assertEquals(JsonPrimitive("-Infinity"), column("weighted_grade", "percentage").last())
        assertEquals(
            listOf(JsonPrimitive("Infinity"), JsonNull, JsonPrimitive(1.5)),
            column("criterion_grade", "exact_percent"),
        )
    }

    @Test
    fun the_schema_version_is_that_of_the_database() = withSeededDatabase { driver ->
        val document = exportedDocument(driver)

        assertEquals(JsonPrimitive(Database.Schema.version), document["databaseSchemaVersion"])
    }

    @Test
    fun every_table_of_the_database_is_exported_or_excluded_on_purpose() = withSeededDatabase { driver ->
        val tables = driver.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'") {
            it.getString(0)!!
        }

        assertEquals(snapshot(driver).tables.map { it.name }.toSet() + excludedTables, tables.toSet())
    }

    @Test
    fun a_failed_read_of_a_late_table_gives_no_snapshot() = withSeededDatabase { driver ->
        val failing = FailingQueryDriver(driver, failOn = "FROM criterion_grade")
        val dao = DataExportDaoImpl(Database(failing).exportQueries, SqlTestDispatchers)

        assertEquals(None, dao.readSnapshot())

        failing.failOn = null
        assertTrue(dao.readSnapshot().isSome())
    }

    @Test
    fun all_tables_are_read_inside_one_transaction() = withSeededDatabase { driver ->
        val recording = TransactionRecordingDriver(driver)

        assertTrue(DataExportDaoImpl(Database(recording).exportQueries, SqlTestDispatchers).readSnapshot().isSome())

        assertEquals(List(exportedTables.size) { true }, recording.readsInTransaction)
    }

    /** The order of the sort keys differs from that of the ids, in both directions, and from that of the inserts. */
    @Test
    fun rows_come_in_the_stored_order() = withSeededDatabase { driver ->
        driver.execute(null, "INSERT INTO student VALUES ('carl', 'Carl', 0)", 0).await()
        driver.execute(null, "INSERT INTO student VALUES ('aaron', 'Aaron', 3)", 0).await()

        val students = exportedDocument(driver).getValue("tables").jsonObject.getValue("student").jsonArray

        assertEquals(listOf("carl", "anna", "ben", "aaron"), students.map { it.jsonObject.getValue("id").jsonPrimitive.content })
    }

    private fun withSeededDatabase(block: suspend (SqlDriver) -> Unit) = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            seed(driver)
            block(driver)
        }
    }

    private suspend fun snapshot(driver: SqlDriver): DataSnapshot =
        DataExportDaoImpl(Database(driver).exportQueries, SqlTestDispatchers).readSnapshot().getOrNull()!!

    private suspend fun exportedDocument(driver: SqlDriver): JsonObject =
        Json.parseToJsonElement(DataExportJson.encode(snapshot(driver), "2026-12-27T00:00:00Z", "1")).jsonObject

    private fun canonical(rows: List<Map<String, JsonElement>>): List<String> = rows.map { it.toSortedMap().toString() }.sorted()

    private fun SqlDriver.columnsOf(table: String): List<String> = query("PRAGMA table_info($table)") { it.getString(1)!! }

    /** Read by column name through the driver, with the storage type of each value: independent of the export queries. */
    private fun SqlDriver.storedRows(table: String): List<Map<String, JsonElement>> {
        val columns = columnsOf(table)
        val selected = columns.joinToString { "typeof($it), $it" }
        return query("SELECT $selected FROM $table") { cursor ->
            columns.withIndex().associate { (index, column) -> column to cursor.value(typeAt = index * 2) }
        }
    }

    private fun SqlCursor.value(typeAt: Int): JsonElement {
        val valueAt = typeAt + 1
        return when (val type = getString(typeAt)) {
            "null" -> JsonNull
            "integer" -> JsonPrimitive(getLong(valueAt))
            "real" -> getDouble(valueAt)!!.let { if (it.isFinite()) JsonPrimitive(it) else JsonPrimitive(it.toString()) }
            "text" -> JsonPrimitive(getString(valueAt))
            else -> error("Unexpected storage type $type")
        }
    }

    private fun <T> SqlDriver.query(sql: String, read: (SqlCursor) -> T): List<T> = executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor -> QueryResult.Value(generateSequence { if (cursor.next().value) read(cursor) else null }.toList()) },
        parameters = 0,
    ).value

    /** Damaged rows come before good ones, and lists are written out of their order. */
    private suspend fun seed(driver: SqlDriver) {
        listOf(
            "INSERT INTO built_in_scales_created VALUES (1)",
            "INSERT INTO grade_scale VALUES ('s-ok', 'Noten \"Süd\", 1–6', 10.0, 2, 'share-1')",
            "INSERT INTO grade_scale VALUES ('s-damaged', 'Kaputt', 0.0, 1, NULL)",
            "INSERT INTO grade VALUES ('g-damaged', '6', 2.0, 's-damaged', 1)",
            "INSERT INTO grade VALUES ('g1', 'sehr gut, \"1+\"', 0.9, 's-ok', 2)",
            "INSERT INTO weighted_grade VALUES ('w1', 0.25, 9e999)",
            "INSERT INTO weighted_grade VALUES ('w2', -9e999, 0.5)",
            "INSERT INTO rubric VALUES ('r-ok', 'Vortrag', 'Deutsch', 's-ok', 'ONE_PER_GRADE', 0, 3, 'share-2')",
            "INSERT INTO rubric VALUES ('r-damaged', 'Half', NULL, 's-ok', 'NO_SUCH_MODE', 0, 1, NULL)",
            "INSERT INTO rubric VALUES ('r-draft', 'Entwurf ''ü''', NULL, 'gone', 'CUSTOM', 1, 2, NULL)",
            "INSERT INTO criterion VALUES ('c-damaged', 'r-damaged', NULL, 'Half', 0.5, 0)",
            "INSERT INTO criterion VALUES ('c-main', 'r-ok', NULL, 'Inhalt', 1.0, 0)",
            "INSERT INTO criterion VALUES ('c-sub', 'r-ok', 'c-main', 'Zeile\neins', 1.0, 0)",
            "INSERT INTO custom_level VALUES ('r-draft', 'l1', 'Gut', 0.5, 0)",
            "INSERT INTO descriptor VALUES ('r-ok', 'c-sub', 'g1', 'Klar; \"laut\", \tfrei\r\nund 😀')",
            "INSERT INTO share_origin VALUES ('share-2', 'ES', NULL, 6)",
            "INSERT INTO share_origin VALUES ('share-1', 'DE', 'Köln', 5)",
            "INSERT INTO school_class VALUES ('9b', '9b Köln', 1, 1)",
            "INSERT INTO student VALUES ('anna', 'Änne O''Brien', 1)",
            "INSERT INTO student VALUES ('ben', 'Ben', 2)",
            "INSERT INTO class_student VALUES ('9b', 'anna', 0)",
            "INSERT INTO evaluation VALUES ('e1', 'r-ok', 'Prüfung 1', '9b', 1)",
            "INSERT INTO evaluation_student VALUES ('e1', 'anna', 0, 0)",
            "INSERT INTO evaluation_student VALUES ('e1', 'ben', 1, 1)",
            "INSERT INTO criterion_grade VALUES ('e1', 'anna', 'c-main', 'g1', 9e999)",
            "INSERT INTO criterion_grade VALUES ('e1', 'anna', 'c-sub', 'g1', NULL)",
            "INSERT INTO criterion_grade VALUES ('e1', 'ben', 'c-sub', 'g1', 1.5)",
        ).forEach { driver.execute(null, it, 0).await() }
    }
}
