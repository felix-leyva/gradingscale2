package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** After a take-over the account decides which shipped scales there are: they are never seeded again. */
class BuiltInAdoptionTest {
    private val shipped = SetupDevice.SHIPPED

    private suspend fun SyncWorld.scaleRows() = driver.rows("SELECT * FROM grade_scale ORDER BY id") +
        driver.rows("SELECT * FROM grade ORDER BY uuid")

    private suspend fun SetupDevice.rowsOfANewInstallation() = otherDevice("uid-9").let {
        it.scaleDao.createBuiltInGradeScales(shipped).assertWritten()
        it.scaleRows()
    }

    private suspend fun SetupDevice.isMarkedAsCreated() = world.driver.rows("SELECT * FROM built_in_scales_created").size == 1

    @Test
    fun a_new_account_gets_the_rows_of_a_new_installation() = setupTest {
        openApp()
        settle()

        assertEquals(rowsOfANewInstallation(), world.scaleRows())
        assertInSync("uid-1")
    }

    @Test
    fun scales_that_were_created_before_stay_as_they_are() = setupTest {
        world.scaleDao.createBuiltInGradeScales(shipped).assertWritten()
        val before = world.scaleRows()

        openApp()
        settle()

        assertEquals(before, world.scaleRows())
        assertInSync("uid-1")
    }

    @Test
    fun scales_that_the_teacher_deleted_do_not_come_back_with_a_new_account() = setupTest {
        world.scaleDao.createBuiltInGradeScales(shipped).assertWritten()
        world.scaleDao.deleteGradeScale("builtin-1").assertWritten()
        world.scaleDao.deleteGradeScale("builtin-2").assertWritten()

        openApp()
        settle()

        assertEquals(emptyList(), names("grade_scale", "id"))
        assertInSync("uid-1")
    }

    @Test
    fun nothing_is_seeded_later_in_an_account_that_has_rows() = setupTest {
        fill()
        openApp()
        settle()

        assertEquals(true, isMarkedAsCreated())
        world.scaleDao.createBuiltInGradeScales(shipped).assertWritten()
        assertEquals(listOf("scale-a"), names("grade_scale", "id"))
    }
}
