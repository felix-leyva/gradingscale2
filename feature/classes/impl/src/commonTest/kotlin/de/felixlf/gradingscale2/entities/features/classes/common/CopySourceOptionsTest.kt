package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.archived8b
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.club
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summary
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CopySourceOptionsTest {
    @Test
    fun copySources_activeFirst_thenArchived_eachInUseCaseOrder() {
        val archived7a = SchoolClass("7a", "7a", archived = true)
        val options = CopySourceOptions.of(listOf(summary(archived7a), summary(archived8b), summary(nineB), summary(club)))

        assertEquals(listOf("9b", "club", "7a", "8b"), options.map { it.classId })
        assertEquals(listOf(false, false, true, true), options.map { it.isArchived })
        assertEquals(listOf(2, 2, 0, 1), options.map { it.studentCount })
    }

    @Test
    fun copySources_blankName_keptAndMarked() {
        val options = CopySourceOptions.of(listOf(summary(SchoolClass("x", "  "))))

        assertEquals("x", options.single().classId)
        assertTrue(options.single().isNameMissing)
    }

    @Test
    fun copySources_empty() {
        assertTrue(CopySourceOptions.of(emptyList()).isEmpty())
    }
}
