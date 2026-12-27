package de.felixlf.gradingscale2.db

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareOrigin
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedCopyDaoSqlTest {
    private val shareId = checkNotNull(ShareId.parseOrNull("3q2-7wAAQJmZ8Q2qVb1aWg"))
    private val scaleShareId = checkNotNull(ShareId.parseOrNull("AAAAAAAAAAAAAAAAAAAAAA"))
    private val origin = ShareOrigin(shareId, country = "DE", city = "Berlin", importedAt = 42)
    private val scale = GradeScale(
        id = "scale",
        gradeScaleName = "German grades",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade("2", 0.5, "scale", "German grades", "z-second"),
            Grade("1", 0.5, "scale", "German grades", "a-first"),
        ),
    )
    private val rubric = Rubric(
        id = "rubric",
        name = "Oral exam",
        gradeScaleId = "scale",
        criteria = persistentListOf(Criterion("c1", "Content", 1.0)),
        descriptors = persistentListOf(Descriptor("rubric", "c1", "z-second", "Fluent")),
    )
    private val copy = SharedCopy(CopyScale.New(scale, shareId), rubric, origin)

    private class World(val driver: app.cash.sqldelight.db.SqlDriver) {
        private val database = Database(driver)
        private val rubrics = RubricSyncExecutor(
            database.rubricQueries,
            RubricDbMapper { _, _, _ -> },
            RubricCriteriaSync(database.rubricQueries),
        )
        val dao: SharedCopyDao = SharedCopyDaoImpl(
            database.gradeScaleQueries,
            database.rubricQueries,
            database.shareOriginQueries,
            rubrics,
            SqlTestDispatchers,
        )
        val scales = GradeScaleDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })

        suspend fun count(table: String): String? = driver.value("SELECT COUNT(*) FROM $table")
    }

    private fun daoTest(block: suspend World.() -> Unit) = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            World(driver).block()
        }
    }

    @Test
    fun a_rubric_copy_is_stored_with_its_scale_source_and_origin() = daoTest {
        assertEquals(Some(Unit), dao.insert(copy))

        val stored = scales.getGradeScaleById("scale").first()
        assertEquals(listOf("2", "1"), stored?.sortedGrades?.map { it.namedGrade }, "tied grades keep their order")
        assertEquals(100.0, stored?.totalPoints)
        assertEquals(shareId.value, driver.value("SELECT source_share_id FROM grade_scale WHERE id = 'scale'"))
        assertEquals(shareId.value, driver.value("SELECT source_share_id FROM rubric WHERE id = 'rubric'"))
        assertEquals("Fluent", driver.value("SELECT text FROM descriptor WHERE rubric_id = 'rubric'"))
        assertEquals(
            listOf(
                ImportedItem(SharedType.Rubrics, "rubric", shareId.value, "DE", "Berlin", 42),
                ImportedItem(SharedType.GradeScales, "scale", shareId.value, "DE", "Berlin", 42),
            ),
            dao.getImportedItems().first(),
        )
    }

    @Test
    fun a_reused_scale_is_not_written() = daoTest {
        driver.sql("INSERT INTO grade_scale VALUES ('mine', 'Mine', 10.0, 1, NULL)")

        val reusing = SharedCopy(CopyScale.Reused("mine"), rubric.copy(gradeScaleId = "mine"), origin)

        assertEquals(Some(Unit), dao.insert(reusing))
        assertEquals("1", count("grade_scale"))
        assertEquals(null, driver.value("SELECT source_share_id FROM grade_scale"))
        assertEquals(listOf(SharedType.Rubrics), dao.getImportedItems().first().map { it.type })
    }

    @Test
    fun a_failure_at_the_rubric_leaves_nothing_of_the_copy() = daoTest {
        driver.sql("INSERT INTO rubric VALUES ('rubric', 'Mine', NULL, 'gone', 'ONE_PER_GRADE', 0, 1, NULL)")

        assertEquals(None, dao.insert(copy))

        assertEquals("0", count("grade_scale"))
        assertEquals("0", count("grade"))
        assertEquals("0", count("share_origin"))
        assertEquals("Mine", driver.value("SELECT name FROM rubric"))
    }

    @Test
    fun a_failure_after_the_rubric_leaves_nothing_of_the_copy() = daoTest {
        driver.sql("CREATE TRIGGER refuse BEFORE INSERT ON share_origin BEGIN SELECT RAISE(ABORT, 'no'); END")

        assertEquals(None, dao.insert(copy))

        listOf("grade_scale", "grade", "rubric", "criterion", "descriptor").forEach { assertEquals("0", count(it), it) }
    }

    @Test
    fun a_taken_scale_id_and_a_missing_reused_scale_are_refused() = daoTest {
        assertEquals(None, dao.insert(SharedCopy(CopyScale.Reused("gone"), rubric.copy(gradeScaleId = "gone"), origin)))
        assertEquals("0", count("rubric"))

        driver.sql("INSERT INTO grade_scale VALUES ('scale', 'Mine', 10.0, 1, NULL)")
        assertEquals(None, dao.insert(copy))
        assertEquals("0", count("rubric"))
        assertEquals("Mine", driver.value("SELECT grade_scale_name FROM grade_scale"))
    }

    @Test
    fun a_second_import_and_one_after_deleting_the_copy_keep_the_latest_date() = daoTest {
        val later = SharedCopy(
            CopyScale.Reused("scale"),
            rubric.copy(id = "rubric-2", criteria = persistentListOf(Criterion("c2", "Content", 1.0)), descriptors = persistentListOf()),
            origin.copy(importedAt = 100),
        )
        dao.insert(copy)

        assertEquals(Some(Unit), dao.insert(later))
        assertEquals("100", driver.value("SELECT imported_at FROM share_origin"))

        driver.sql("DELETE FROM rubric")
        assertEquals(Some(Unit), dao.insert(later.copy(origin = origin.copy(importedAt = 200))))
        assertEquals("200", driver.value("SELECT imported_at FROM share_origin"))
    }

    @Test
    fun of_two_copies_of_one_share_the_newer_is_listed_first() = daoTest {
        fun copyWithId(id: String) = SharedCopy(
            CopyScale.Reused("scale"),
            rubric.copy(id = id, criteria = persistentListOf(Criterion("c-$id", "Content", 1.0)), descriptors = persistentListOf()),
            origin,
        )
        dao.insert(copy)

        // An id which sorts before the first one, so that only the order of creation puts it on top.
        assertEquals(Some(Unit), dao.insert(copyWithId("a-newer")))

        val rubrics = dao.getImportedItems().first().filter { it.type == SharedType.Rubrics }
        assertEquals(listOf("a-newer", "rubric"), rubrics.map { it.itemId })
    }

    @Test
    fun a_scale_with_its_own_share_gets_place_and_time_too() = daoTest {
        dao.insert(SharedCopy(CopyScale.New(scale, scaleShareId), rubric, origin))

        val scaleItem = dao.getImportedItems().first().single { it.type == SharedType.GradeScales }
        assertEquals(ImportedItem(SharedType.GradeScales, "scale", scaleShareId.value, "DE", "Berlin", 42), scaleItem)
    }

    @Test
    fun a_source_without_origin_is_listed_without_a_place() = daoTest {
        driver.sql("INSERT INTO grade_scale VALUES ('synced', 'Synced', 10.0, 1, 'other-share')")

        assertEquals(
            listOf(ImportedItem(SharedType.GradeScales, "synced", "other-share", null, null, null)),
            dao.getImportedItems().first(),
        )
    }

    @Test
    fun an_update_keeps_the_source() = daoTest {
        dao.insert(copy)

        assertTrue(scales.upsertGradeScale(scale.copy(gradeScaleName = "Renamed")).isSome())

        assertEquals(shareId.value, driver.value("SELECT source_share_id FROM grade_scale"))
    }

    @Test
    fun an_upgraded_database_takes_an_import() = runBlocking {
        OldDatabase.create(10L).use { driver ->
            driver.sql("INSERT INTO grade_scale VALUES ('mine', 'Mine', 10.0, 1, NULL)")
            DatabaseSchemaInitializer(driver).initSchema()
            val world = World(driver)

            assertEquals(Some(Unit), world.dao.insert(copy))
            assertEquals("2", world.count("grade_scale"))
        }
    }
}
