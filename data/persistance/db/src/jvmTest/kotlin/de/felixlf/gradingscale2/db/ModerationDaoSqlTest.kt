package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.ModerationDao
import de.felixlf.gradingscale2.entities.daos.ModerationDaoImpl
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What this device leaves out of the shared items (#298), on real SQLite. */
class ModerationDaoSqlTest {
    private val older = HiddenShare(shareId('B'), SharedType.GradeScales, "Points", hiddenAt = 5)
    private val newer = HiddenShare(shareId('A'), SharedType.Rubrics, "Oral exam", hiddenAt = 9)
    private val named = BlockedSharer(code('B'), "R. Klein", "Oral exam", blockedAt = 5)
    private val unnamed = BlockedSharer(code('A'), null, "Points", blockedAt = 9)

    private fun shareId(char: Char) = checkNotNull(ShareId.parseOrNull(char.toString().repeat(22)))

    private fun code(char: Char) = checkNotNull(SharerCode.parseOrNull(char.toString().repeat(22)))

    private fun daoOf(driver: SqlDriver): ModerationDao = ModerationDaoImpl(Database(driver).moderationQueries, SqlTestDispatchers)

    private fun daoTest(block: suspend (SqlDriver, ModerationDao) -> Unit) = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            block(driver, daoOf(driver))
        }
    }

    @Test
    fun both_lists_come_newest_first_with_all_they_show() = daoTest { _, dao ->
        assertEquals(emptyList(), dao.observeHidden().first())
        assertEquals(emptyList(), dao.observeBlocked().first())

        listOf(older, newer).forEach { assertEquals(Some(Unit), dao.hide(it)) }
        listOf(named, unnamed).forEach { assertEquals(Some(Unit), dao.block(it)) }

        assertEquals(listOf(newer, older), dao.observeHidden().first())
        assertEquals(listOf(unnamed, named), dao.observeBlocked().first())
    }

    @Test
    fun hiding_and_blocking_twice_keep_one_entry_with_the_latest() = daoTest { _, dao ->
        dao.hide(older)
        dao.block(named)

        assertEquals(Some(Unit), dao.hide(older.copy(hiddenAt = 20)))
        assertEquals(Some(Unit), dao.block(named.copy(sharedBy = null, fromItem = "Essay", blockedAt = 20)))

        assertEquals(listOf(older.copy(hiddenAt = 20)), dao.observeHidden().first())
        assertEquals(listOf(BlockedSharer(named.code, null, "Essay", 20)), dao.observeBlocked().first())
    }

    @Test
    fun taking_back_removes_only_that_one_and_may_come_twice() = daoTest { _, dao ->
        listOf(older, newer).forEach { dao.hide(it) }
        listOf(named, unnamed).forEach { dao.block(it) }

        repeat(2) {
            assertEquals(Some(Unit), dao.show(newer.id))
            assertEquals(Some(Unit), dao.unblock(unnamed.code))
        }

        assertEquals(listOf(older), dao.observeHidden().first())
        assertEquals(listOf(named), dao.observeBlocked().first())
    }

    @Test
    fun an_open_list_follows_every_change() = daoTest { _, dao ->
        dao.observeHidden().test {
            assertEquals(emptyList(), awaitItem())
            dao.hide(older)
            assertEquals(listOf(older), awaitItem())
            dao.show(older.id)
            assertEquals(emptyList(), awaitItem())
        }
    }

    @Test
    fun a_failed_write_says_so() = daoTest { driver, dao ->
        driver.sql("DROP TABLE hidden_share")
        driver.sql("DROP TABLE blocked_sharer")

        assertEquals(None, dao.hide(older))
        assertEquals(None, dao.block(named))
    }

    @Test
    fun a_row_which_cannot_be_read_does_not_hide_the_others() = daoTest { driver, dao ->
        dao.hide(older)
        dao.block(named)
        driver.sql("INSERT INTO hidden_share VALUES ('no id', 'rubrics', 'Broken', 30)")
        driver.sql("INSERT INTO hidden_share VALUES ('${"C".repeat(22)}', 'classes', 'Of a later version', 30)")
        driver.sql("INSERT INTO blocked_sharer VALUES ('no code', NULL, 'Broken', 30)")

        assertEquals(listOf(older), dao.observeHidden().first())
        assertEquals(listOf(named), dao.observeBlocked().first())
    }

    /** The names are stored: another one would lose what teachers have hidden. */
    @Test
    fun the_type_is_stored_by_its_wire_name() = daoTest { driver, dao ->
        listOf(older, newer).forEach { dao.hide(it) }

        val types = driver.rows("SELECT type FROM hidden_share ORDER BY hidden_at").map { it["type"] }
        assertEquals(listOf<String?>("gradeScales", "rubrics"), types)
    }

    @Test
    fun an_upgrade_keeps_the_data_and_takes_both_lists() = runBlocking {
        EARLIER_VERSIONS.forEach { version ->
            OldDatabase.create(version).use { driver ->
                driver.sql("INSERT INTO grade_scale VALUES ('mine', 'Mine', 10.0, 1, 'share')")
                driver.sql("INSERT INTO share_origin VALUES ('share', 'DE', 'Köln', 5)")
                val before = driver.dump()

                DatabaseSchemaInitializer(driver).initSchema()

                val after = driver.dump()
                listOf("grade_scale", "share_origin").forEach { assertEquals(before[it], after[it], "$it from $version") }
                assertTrue(listOf("hidden_share", "blocked_sharer").all { after.getValue(it).isEmpty() })
                val dao = daoOf(driver)
                assertEquals(Some(Unit), dao.hide(newer))
                assertEquals(Some(Unit), dao.block(unnamed))
            }
        }
    }

    @Test
    fun an_upgraded_database_has_the_tables_of_a_new_one() = daoTest { new, _ ->
        val statements = "SELECT sql FROM sqlite_master WHERE name IN ('hidden_share', 'blocked_sharer') ORDER BY name"
        assertEquals(2, new.rows(statements).size)
        EARLIER_VERSIONS.forEach { version ->
            OldDatabase.create(version).use { upgraded ->
                DatabaseSchemaInitializer(upgraded).initSchema()

                assertEquals(new.rows(statements), upgraded.rows(statements), "from $version")
            }
        }
    }

    private companion object {
        /** 14 is the version right before the two tables; 12 comes through 13.sqm as well. */
        val EARLIER_VERSIONS = listOf(12L, 14L)
    }
}
