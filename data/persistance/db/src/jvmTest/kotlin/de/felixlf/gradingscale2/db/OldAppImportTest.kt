package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.localdata.OldCopiesLeftMark
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.oldapp.OldAppDatabaseSource
import de.felixlf.gradingscale2.oldapp.OldAppImportImpl
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import de.felixlf.gradingscale2.oldapp.OldAppImportResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The old app's shipped database, edited as a teacher would, imported into the real schema. */
class OldAppImportTest {

    private class Harness(val old: OldAppFiles, val driver: FailingDriver) {
        private val database = Database(driver)
        val scaleDao = GradeScaleDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })
        val weightedDao = WeightedGradeDaoImpl(DbToWeightedGradeMapperImpl(), database.weightedGradeQueries, SqlTestDispatchers)
        val import = importFrom(old)

        fun importFrom(source: OldAppDatabaseSource) = OldAppImportImpl(source, database, OldAppImportMarker(driver))

        suspend fun removeAllData() = LocalDataDaoImpl(
            database.localDataQueries,
            LocalDataSql(database.localDataQueries),
            LocalDataRemovalMark(driver),
            OldAppImportMarker(driver),
            { Some(Unit) },
            database.syncLocalDataQueries,
            OldCopiesLeftMark(driver),
            SqlTestDispatchers,
        ).removeAll("uid-a").assertWritten()

        suspend fun scales(): List<GradeScale> = scaleDao.getGradeScales().first()

        /** Without the two that arrive from every old install, because this app does not ship them any more (#391). */
        suspend fun scalesOfTheTeacher(): List<GradeScale> = scales().filterNot { it.gradeScaleName in retiredNames }

        suspend fun weighted(): List<WeightedGrade> = weightedDao.getAllWeightedGrades().first()
    }

    private fun importTest(block: suspend Harness.() -> Unit) = runBlocking {
        val jdbc = SqlClassesDaosFactory.inMemoryDriver()
        DatabaseSchemaInitializer(jdbc).initSchema()
        OldAppFiles().use { old -> Harness(old, FailingDriver(jdbc)).block() }
        jdbc.close()
    }

    private fun scale(id: String, firstName: String, name: String = firstName) =
        "INSERT INTO GradeScale (id, gradeScaleName, gradeScaleId) VALUES ('$id', '$name', '$firstName')"

    private fun grade(id: String, name: String, percentage: Double, scale: String) =
        "INSERT INTO Grade (namedGrade, percentage, pointedGrade, namedGrade2, nameOfScale, id) " +
            "VALUES ('$name', $percentage, 0.0, '', '$scale', '$id')"

    private fun weightedGrade(id: String, percentage: Double, weight: Double) =
        "INSERT INTO WeightedGrade (percentage, weight, scaleId, id) VALUES ($percentage, $weight, 'calculation', '$id')"

    @Test
    fun a_renamed_scale_keeps_its_new_name_and_its_grades_and_weighted_grades_keep_their_order() = importTest {
        old.install().edit(
            scale("s-1", firstName = "Math", name = "Math 9b"),
            grade("g-z", "Pass", 0.5, "Math"),
            grade("g-a", "Top", 0.9, "Math"),
            weightedGrade("w-z", 0.8, 2.0),
            weightedGrade("w-a", 0.25, 1.0),
        )

        assertEquals(OldAppImportResult.Imported(scales = 3, weightedGrades = 2, repairedValues = 0), import.run())

        val expected = persistentListOf(Grade("Pass", 0.5, "s-1", "Math 9b", "g-z"), Grade("Top", 0.9, "s-1", "Math 9b", "g-a"))
        assertEquals(listOf(GradeScale("s-1", "Math 9b", 10.0, expected)), scalesOfTheTeacher())
        assertEquals(listOf(WeightedGrade(0.8, 2.0, "w-z"), WeightedGrade(0.25, 1.0, "w-a")), weighted())
    }

    @Test
    fun of_the_untouched_shipped_scales_only_those_that_this_app_does_not_ship_arrive_once() = importTest {
        // Opens the database for ids().
        old.install().edit()
        val shippedIds = old.ids()

        assertEquals(OldAppImportResult.Imported(scales = 2, weightedGrades = 0, repairedValues = 0), import.run())

        val imported = scales()
        assertEquals(listOf(GRUNDSCHULE to 6, HAMBURG to 23), imported.map { it.gradeScaleName to it.grades.size })
        assertEquals(
            listOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.23, "6" to 0.01),
            imported.first().grades.map { it.namedGrade to it.percentage },
        )
        assertHasNewIds(imported, shippedIds)

        assertEquals(OldAppImportResult.AlreadyDone, import.run())
        assertEquals(imported, scales())
    }

    /** Every install of the old app has the shipped ids, so a copy that belongs to the teacher must not keep them. */
    private fun assertHasNewIds(scales: List<GradeScale>, shippedIds: Set<String>) {
        val ids = scales.flatMap { scale -> scale.grades.map { it.uuid } + scale.id }
        assertEquals(emptyList(), ids.filter { it in shippedIds })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun a_scale_that_this_app_ships_too_is_imported_once_it_was_edited() = importTest {
        val name = "Germany_KMK-Standard-Notenschlüssel für Oberstufe und Abiturprüfungen"
        old.install().edit("UPDATE Grade SET percentage = 0.96 WHERE namedGrade = '15 (1+)' AND nameOfScale = '$name'")
        val shippedIds = old.ids()

        import.run()

        assertEquals(listOf(name to 16), scalesOfTheTeacher().map { it.gradeScaleName to it.grades.size })
        assertHasNewIds(scales(), shippedIds)
    }

    @Test
    fun an_edited_shipped_scale_arrives_once_with_the_changes_of_the_teacher() = importTest {
        old.install().edit(
            "UPDATE Grade SET percentage = 0.93 WHERE namedGrade = '1' AND nameOfScale = 'Germany_Grundschule'",
            "UPDATE GradeScale SET gradeScaleName = 'My Hamburg' WHERE gradeScaleId = 'Germany_Hamburg STS7-STS10'",
        )

        val shippedIds = old.ids()

        import.run()

        assertEquals(listOf(GRUNDSCHULE to 6, "My Hamburg" to 23), scales().map { it.gradeScaleName to it.grades.size })
        assertEquals(0.93, scales().first().grades.first().percentage)
        assertHasNewIds(scales(), shippedIds)
    }

    @Test
    fun an_empty_scale_arrives_and_a_grade_without_a_scale_does_not() = importTest {
        old.install().edit(scale("s-1", "Empty"), grade("g-1", "Lost", 0.5, "Deleted scale"))

        import.run()

        assertEquals(listOf(GradeScale("s-1", "Empty", 10.0, persistentListOf())), scalesOfTheTeacher())
    }

    @Test
    fun two_scales_that_shared_their_grades_each_get_them() = importTest {
        old.install().edit(scale("s-1", "Same"), scale("s-2", "Same", name = "Copy"), grade("g-1", "Pass", 0.5, "Same"))

        import.run()

        val (first, second) = scalesOfTheTeacher()
        assertEquals(listOf("g-1"), first.grades.map { it.uuid })
        assertEquals(listOf("Pass" to 0.5), second.grades.map { it.namedGrade to it.percentage })
        assertNotEquals("g-1", second.grades.single().uuid)
    }

    @Test
    fun values_outside_their_range_are_moved_into_it_and_counted() = importTest {
        old.install().edit(
            scale("s-1", "Odd"),
            grade("g-1", "High", 1.2, "Odd"),
            grade("g-2", "Low", -0.1, "Odd"),
            weightedGrade("w-1", 1.5, -2.0),
            weightedGrade("w-2", 0.5, 1.0),
        )

        assertEquals(OldAppImportResult.Imported(scales = 3, weightedGrades = 2, repairedValues = 3), import.run())

        assertEquals(listOf(1.0, 0.0), scalesOfTheTeacher().single().grades.map { it.percentage })
        assertEquals(listOf(WeightedGrade(1.0, 0.0, "w-1"), WeightedGrade(0.5, 1.0, "w-2")), weighted())
    }

    @Test
    fun imported_scales_are_listed_after_the_stored_ones() = importTest {
        val builtIn = GradeScale("builtin-0", "Built in", 10.0, persistentListOf(Grade("1", 0.9, "builtin-0", "Built in", "builtin-0-0")))
        scaleDao.createBuiltInGradeScales(persistentListOf(builtIn))
        old.install().edit(scale("s-1", "Mine"))

        import.run()

        assertEquals(listOf("Built in", GRUNDSCHULE, HAMBURG, "Mine"), scales().map { it.gradeScaleName })
    }

    @Test
    fun a_failed_write_leaves_nothing_and_the_next_start_imports_everything() = importTest {
        old.install().edit(scale("s-1", "Mine"), weightedGrade("w-1", 0.5, 1.0))
        driver.failOn = "weighted_grade"

        assertEquals(OldAppImportResult.Failed, import.run())
        assertEquals(emptyList(), scales())

        driver.failOn = null
        assertEquals(OldAppImportResult.Imported(scales = 3, weightedGrades = 1, repairedValues = 0), import.run())
        assertEquals(listOf("s-1"), scalesOfTheTeacher().map { it.id })
    }

    @Test
    fun a_second_start_adds_nothing() = importTest {
        old.install().edit(scale("s-1", "Mine"))
        import.run()
        scales().forEach { scaleDao.deleteGradeScale(it.id) }

        assertEquals(OldAppImportResult.AlreadyDone, import.run())

        assertEquals(emptyList(), scales())
    }

    @Test
    fun data_that_was_removed_does_not_come_back_from_an_import_that_failed_before() = importTest {
        old.install().edit(scale("s-1", "Mine"), weightedGrade("w-1", 0.5, 1.0))
        driver.failOn = "weighted_grade"
        assertEquals(OldAppImportResult.Failed, import.run())
        driver.failOn = null

        removeAllData()

        assertEquals(OldAppImportResult.AlreadyDone, import.run())
        assertEquals(emptyList(), scales())
        assertEquals(emptyList(), weighted())
    }

    @Test
    fun a_removal_while_the_import_reads_wins() = importTest {
        old.install().edit(scale("s-1", "Mine"))
        val slowSource = object : OldAppDatabaseSource by old {
            override suspend fun <T> withCopy(read: suspend (SqlDriver) -> T): T = old.withCopy(read).also { removeAllData() }
        }

        assertEquals(OldAppImportResult.AlreadyDone, importFrom(slowSource).run())

        assertEquals(emptyList(), scales())
    }

    @Test
    fun a_new_install_has_nothing_to_import() = importTest {
        assertEquals(OldAppImportResult.NoOldData, import.run())
    }

    @Test
    fun the_old_database_is_left_as_it_was() = importTest {
        old.install().edit(scale("s-1", "Mine"))
        val before = old.contents()

        import.run()

        assertEquals(2, before.size, "the change is expected in the write-ahead log")
        assertEquals(before, old.contents())
    }

    @Test
    fun a_file_that_is_no_database_fails_and_stays() = importTest {
        old.database.writeText("not a database, but it must survive")

        assertEquals(OldAppImportResult.Failed, import.run())

        assertTrue(old.database.exists())
    }

    private companion object {
        const val GRUNDSCHULE = "Germany_Grundschule"
        const val HAMBURG = "Germany_Hamburg STS7-STS10"
        val retiredNames = setOf(GRUNDSCHULE, HAMBURG)
    }
}
