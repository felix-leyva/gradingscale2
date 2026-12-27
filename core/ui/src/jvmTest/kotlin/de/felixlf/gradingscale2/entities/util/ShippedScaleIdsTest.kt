package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Stored on every device and, with sync, on the server: a released id never changes (#97). */
class ShippedScaleIdsTest {
    private val generator = ResourceGradeScaleGenerator(
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val immediate = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        },
    )

    @Test
    fun `every shipped scale and grade has its fixed id`() = runTest {
        val scales = generator.getGradeScales()

        assertEquals((0..9).map { "builtin-$it" }, scales.map { it.id })
        assertEquals(158, scales.flatMap { it.grades }.map { it.uuid }.toSet().size)
        scales.forEach { scale ->
            assertEquals(scale.grades.indices.map { "${scale.id}-$it" }, scale.grades.map { it.uuid })
            assertEquals(setOf(scale.id), scale.grades.map { it.idOfGradeScale }.toSet())
        }
    }

    @Test
    fun `two installs generate the same scales`() = runTest {
        assertEquals(generator.getGradeScales(), generator.getGradeScales())
    }

    @Test
    fun `the ids are server keys as they are`() = runTest {
        generator.getGradeScales().forEach { scale ->
            val key = RowKeyCodec.encode(RowKey(SyncCollectionType.GradeScales, persistentListOf(scale.id))).getOrNull()
            assertEquals("gradeScales~${scale.id}", key)
            scale.grades.forEach { grade ->
                val gradeKey = RowKeyCodec.encode(RowKey(SyncCollectionType.GradeScales, persistentListOf(grade.uuid))).getOrNull()
                assertEquals("gradeScales~${grade.uuid}", gradeKey)
            }
        }
    }
}
