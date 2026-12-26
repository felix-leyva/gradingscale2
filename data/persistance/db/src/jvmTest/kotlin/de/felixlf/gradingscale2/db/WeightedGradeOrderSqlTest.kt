package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class WeightedGradeOrderSqlTest {

    // Ids in neither alphabetical nor reverse order, so only insertion order passes
    private val entries = listOf("m", "z", "a").map { WeightedGrade(percentage = 0.5, weight = 1.0, uuid = it) }

    @Test
    fun editing_an_entry_changes_only_that_entry_and_keeps_its_place() = withDao { dao ->
        entries.forEach { dao.upsertWeightedGrade(it) }
        val edited = WeightedGrade(percentage = 0.9, weight = 2.0, uuid = "m")

        dao.upsertWeightedGrade(edited)

        assertEquals(listOf(edited) + entries.drop(1), dao.getAllWeightedGrades().first())
    }

    @Test
    fun an_entry_added_after_an_edit_goes_to_the_end() = withDao { dao ->
        entries.forEach { dao.upsertWeightedGrade(it) }
        dao.upsertWeightedGrade(entries[1])

        dao.upsertWeightedGrade(WeightedGrade(percentage = 0.1, weight = 1.0, uuid = "b"))

        assertEquals(listOf("m", "z", "a", "b"), dao.getAllWeightedGrades().first().map { it.uuid })
    }

    private fun withDao(block: suspend (WeightedGradeDaoImpl) -> Unit) = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            block(WeightedGradeDaoImpl(DbToWeightedGradeMapperImpl(), Database(driver).weightedGradeQueries, SqlTestDispatchers))
        }
    }
}
