package de.felixlf.gradingscale2.entities.usecases

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.TestDispatcherProvider
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import de.felixlf.gradingscale2.entities.repositories.DataExportRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeDataExportDao
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class GetExportSummaryUseCaseTest {
    /** Rows no model would take: they are in the file too, so they count. */
    private fun table(name: String, rows: Int) =
        ExportTable(name, List(rows) { JsonObject(mapOf("damaged" to JsonPrimitive(it))) }.toImmutableList())

    private val dao = FakeDataExportDao(
        Some(
            DataSnapshot(
                schemaVersion = 7L,
                tables = persistentListOf(
                    table("grade_scale", 9),
                    table("criterion_grade", 8),
                    table("evaluation_student", 7),
                    table("evaluation", 6),
                    table("student", 25),
                    table("school_class", 3),
                    table("rubric", 4),
                ),
            ),
        ),
    )

    private fun TestScope.createSUT() = GetExportSummaryUseCaseImpl(
        dataExportRepository = DataExportRepositoryImpl(dao),
        dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    )

    @Test
    fun each_count_comes_from_its_own_table() = runTest {
        assertEquals(ExportSummary(rubrics = 4, classes = 3, students = 25, evaluations = 6).right(), createSUT()())
    }

    @Test
    fun an_empty_database_counts_nothing() = runTest {
        dao.snapshot = Some(DataSnapshot(7L, persistentListOf(table("rubric", 0))))

        assertEquals(ExportSummary(rubrics = 0, classes = 0, students = 0, evaluations = 0).right(), createSUT()())
    }

    @Test
    fun a_failed_read_gives_no_counts() = runTest {
        dao.snapshot = None

        assertEquals(DataExportError.ReadFailed.left(), createSUT()())
    }
}
