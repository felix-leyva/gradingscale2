package de.felixlf.gradingscale2.entities.usecases

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.entities.TestDispatcherProvider
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import de.felixlf.gradingscale2.entities.repositories.DataExportRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeDataExportDao
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ExportDataAsJsonUseCaseTest {

    private val row = JsonObject(mapOf("id" to JsonPrimitive("anna")))
    private val dao = FakeDataExportDao(Some(DataSnapshot(7L, persistentListOf(ExportTable("student", persistentListOf(row))))))

    private fun TestScope.createSUT() = ExportDataAsJsonUseCaseImpl(
        dataExportRepository = DataExportRepositoryImpl(dao),
        dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    )

    @Test
    fun the_file_holds_the_snapshot_and_is_named_after_the_day_of_the_export() = runTest {
        val before = Clock.System.now()

        val file = createSUT()().getOrNull()!!

        val document = Json.parseToJsonElement(file.content).jsonObject
        val exportedAt = document.getValue("exportedAt").jsonPrimitive.content
        assertTrue(Instant.parse(exportedAt) in before..Clock.System.now())
        assertEquals("gradingscale-${exportedAt.substring(0, 10)}.json", file.name)
        assertTrue(Regex("gradingscale-\\d{4}-\\d{2}-\\d{2}\\.json").matches(file.name), file.name)
        assertEquals("application/json", file.mimeType)
        assertEquals(JsonPrimitive(BuildConfigs.VERSION_CODE), document["appVersionCode"])
        assertEquals(JsonPrimitive(7L), document["databaseSchemaVersion"])
        assertEquals(listOf(row), document.getValue("tables").jsonObject.getValue("student").jsonArray.toList())
    }

    @Test
    fun a_failed_read_gives_no_file() = runTest {
        dao.snapshot = None

        assertEquals(DataExportError.ReadFailed.left(), createSUT()())
    }
}
