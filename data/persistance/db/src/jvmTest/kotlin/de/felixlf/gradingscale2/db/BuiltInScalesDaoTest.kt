package de.felixlf.gradingscale2.db

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Creating the built-in scales on real SQLite: once, all or nothing, never over stored rows. */
class BuiltInScalesDaoTest {
    /** The scales of the versions up to 2.0.1: the rules must not depend on what is shipped now. */
    private val shipped = ReleasedGradeScales.withFixedIds.map { scale ->
        GradeScale(
            id = scale.id,
            gradeScaleName = scale.name,
            totalPoints = scale.totalPoints,
            grades = scale.grades.map { Grade(it.name, it.percentage, scale.id, scale.name, it.uuid) }.toPersistentList(),
        )
    }.toImmutableList()

    private val own = GradeScale("own", "Mine", 10.0, persistentListOf(Grade("A", 0.7, "own", "Mine", "own-a")))

    private fun daoTest(block: suspend GradeScaleDao.(FailingDriver) -> Unit) = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { jdbc ->
            DatabaseSchemaInitializer(jdbc).initSchema()
            val driver = FailingDriver(jdbc)
            GradeScaleDaoImpl(Database(driver).gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> }).block(driver)
        }
    }

    @Test
    fun two_fresh_installs_hold_identical_rows() {
        val installs = List(2) {
            lateinit var rows: Map<String, List<Map<String, String?>>>
            daoTest { driver ->
                assertEquals(Some(false), areBuiltInGradeScalesCreated())
                assertEquals(Some(Unit), createBuiltInGradeScales(shipped))
                assertEquals(Some(true), areBuiltInGradeScalesCreated())
                assertEquals(shipped, getGradeScales().first())
                assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"), "a new install has nothing to upload")
                assertEquals("0", driver.value("SELECT capture FROM sync_state"))
                rows = driver.dump()
            }
            rows
        }

        assertEquals((1..10).map { "$it" }, installs.first().getValue("grade_scale").map { it["sort_key"] })
        assertEquals((1..158).map { "$it" }, installs.first().getValue("grade").map { it["sort_key"] })
        assertEquals(installs[0], installs[1])
    }

    @Test
    fun a_scale_created_afterwards_is_last() = daoTest {
        assertEquals(Some(Unit), createBuiltInGradeScales(shipped))

        assertTrue(upsertGradeScale(own).isSome())

        assertEquals(shipped + own, getGradeScales().first())
    }

    /** The fixed keys would put the built-in scales before the scale of the teacher. */
    @Test
    fun next_to_an_own_scale_they_are_appended() = daoTest { driver ->
        assertTrue(upsertGradeScale(own).isSome())

        assertEquals(Some(Unit), createBuiltInGradeScales(shipped))

        assertEquals(listOf(own) + shipped, getGradeScales().first())
        listOf("grade_scale", "grade").forEach { table ->
            val keys = driver.rows("SELECT sort_key FROM $table ORDER BY rowid").map { it.getValue("sort_key")!!.toLong() }
            assertEquals(keys.sorted().distinct(), keys, table)
        }
    }

    @Test
    fun a_failure_on_the_last_scale_leaves_no_rows_and_no_flag() = daoTest { driver ->
        listOf("INSERT OR IGNORE INTO built_in_scales_created", "INSERT INTO grade (").forEach { statement ->
            driver.failOn = statement

            assertEquals(None, createBuiltInGradeScales(shipped))

            driver.failOn = null
            assertTrue(getGradeScales().first().isEmpty())
            assertEquals("0", driver.value("SELECT COUNT(*) FROM grade_scale"))
            assertEquals("0", driver.value("SELECT COUNT(*) FROM grade"))
            assertEquals(Some(false), areBuiltInGradeScalesCreated())
        }
        assertEquals(Some(Unit), createBuiltInGradeScales(shipped))
        assertEquals(shipped, getGradeScales().first())
    }

    @Test
    fun a_stored_scale_id_is_never_overwritten() = daoTest { driver ->
        driver.sql("INSERT INTO grade_scale (id, grade_scale_name, total_points) VALUES ('${shipped.last().id}', 'Damaged', 0.0)")

        assertEquals(None, createBuiltInGradeScales(shipped))

        assertEquals("Damaged", driver.value("SELECT grade_scale_name FROM grade_scale"))
        assertEquals(Some(false), areBuiltInGradeScalesCreated())
    }

    @Test
    fun a_stored_grade_is_never_moved_to_another_scale() = daoTest { driver ->
        val own = own.copy(grades = persistentListOf(Grade("A", 0.7, "own", "Mine", shipped.last().grades.last().uuid)))
        assertTrue(upsertGradeScale(own).isSome())

        assertEquals(None, createBuiltInGradeScales(shipped))

        assertEquals(listOf(own), getGradeScales().first())
        assertEquals("1", driver.value("SELECT COUNT(*) FROM grade"))
    }

    @Test
    fun once_created_they_do_not_come_back() = daoTest {
        assertEquals(Some(Unit), createBuiltInGradeScales(shipped))
        shipped.forEach { assertTrue(deleteGradeScale(it.id).isSome()) }

        assertEquals(Some(Unit), createBuiltInGradeScales(shipped))

        assertTrue(getGradeScales().first().isEmpty())
        assertEquals(Some(true), areBuiltInGradeScalesCreated())
    }

    @Test
    fun a_database_that_cannot_be_read_answers_none() = daoTest { driver ->
        driver.sql("DROP TABLE built_in_scales_created")

        assertEquals(None, areBuiltInGradeScalesCreated())
        assertEquals(None, createBuiltInGradeScales(shipped))
        assertTrue(getGradeScales().first().isEmpty())
    }
}
