package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SeenCoachMarksDaoImplTest {
    private val list = CoachMarkScreen.GradeScaleList
    private val calculator = CoachMarkScreen.GradeScaleCalculator

    private fun daoTest(block: suspend (directory: File) -> Unit) = runTest {
        val directory = Files.createTempDirectory("prefs-coach-marks").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun reopened(directory: File) = createJvmPreferenceStore(directory.absolutePath)

    private fun File.preferences() = resolve("preferences.json")

    private suspend fun seenIn(directory: File) = SeenCoachMarksDaoImpl(reopened(directory)).getSeenCoachMarks().first().toSet()

    @Test
    fun a_new_installation_and_a_file_from_before_have_seen_nothing() = daoTest { directory ->
        assertEquals(emptySet(), seenIn(directory))

        directory.preferences().writeText("""{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false}""")

        assertEquals(emptySet(), seenIn(directory))
        assertEquals("s", PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    @Test
    fun each_screen_is_added_to_the_others_and_survives_a_restart() = daoTest { directory ->
        assertTrue(PreferencesDaoImpl(reopened(directory)).setLastSelectedGradeScaleId("s").isSome())

        assertTrue(SeenCoachMarksDaoImpl(reopened(directory)).addSeenCoachMark(calculator).isSome())
        assertEquals(setOf(calculator), seenIn(directory))

        repeat(2) { assertTrue(SeenCoachMarksDaoImpl(reopened(directory)).addSeenCoachMark(list).isSome()) }
        assertEquals(setOf(list, calculator), seenIn(directory))
        assertEquals("s", PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    /** The teacher went back from a newer version, and will update again. */
    @Test
    fun a_screen_of_a_newer_version_is_ignored_and_kept() = daoTest { directory ->
        directory.preferences().writeText("""{"lastSelectedGradeScaleId":null,"seenCoachMarks":["Later","GradeScaleList"]}""")
        assertEquals(setOf(list), seenIn(directory))

        assertTrue(SeenCoachMarksDaoImpl(reopened(directory)).addSeenCoachMark(calculator).isSome())

        assertEquals(setOf(list, calculator), seenIn(directory))
        assertContains(directory.preferences().readText(), "\"Later\"")
    }

    @Test
    fun other_preferences_written_later_keep_what_was_seen() = daoTest { directory ->
        assertTrue(SeenCoachMarksDaoImpl(reopened(directory)).addSeenCoachMark(list).isSome())

        assertTrue(PreferencesDaoImpl(reopened(directory)).setGradingAutoAdvance(false).isSome())

        assertEquals(setOf(list), seenIn(directory))
    }

    @Test
    fun a_write_that_fails_is_none() = runTest {
        val fullDisk = object : Codec<AppPreferences> {
            override suspend fun encode(value: AppPreferences?) = error("Disk full")

            override suspend fun decode(): AppPreferences? = null
        }
        val sut = SeenCoachMarksDaoImpl(storeOf(default = AppPreferences.default, codec = fullDisk))

        assertTrue(sut.addSeenCoachMark(list).isNone())
    }
}
