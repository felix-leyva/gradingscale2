package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.math.roundToInt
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

        assertEquals(listOf(1, 10, 6, 7, 8, 9).map { "builtin-$it" }, scales.map { it.id })
        assertEquals(106, scales.flatMap { it.grades }.map { it.uuid }.toSet().size)
        assertGradesHaveTheIdOfTheirSlot(scales)
    }

    /** Read from the same format, so a deleted one can be rebuilt with the ids it had. */
    @Test
    fun `every retired scale and grade keeps its id`() = runTest {
        val scales = generator.getRetiredGradeScales()

        assertEquals(listOf(0, 2, 3, 4, 5).map { "builtin-$it" }, scales.map { it.id })
        assertEquals(103, scales.flatMap { it.grades }.map { it.uuid }.toSet().size)
        assertGradesHaveTheIdOfTheirSlot(scales)
    }

    private fun assertGradesHaveTheIdOfTheirSlot(scales: List<GradeScale>) {
        scales.forEach { scale ->
            assertEquals(scale.grades.indices.map { "${scale.id}-$it" }, scale.grades.map { it.uuid })
            assertEquals(setOf(scale.id), scale.grades.map { it.idOfGradeScale }.toSet())
        }
    }

    /** The table of the IHK (#391): these limits decide exams, so they are written out here and not computed. */
    @Test
    fun `the IHK scale has the limits of its source`() = runTest {
        val limits = """
            1,0=100 1,1=98 1,2=96 1,3=94 1,4=92 1,5=91 1,6=90 1,7=89 1,8=88 1,9=87
            2,0=85 2,1=84 2,2=83 2,3=82 2,4=81 2,5=79 2,6=78 2,7=77 2,8=75 2,9=74
            3,0=72 3,1=71 3,2=70 3,3=68 3,4=67 3,5=65 3,6=63 3,7=62 3,8=60 3,9=58
            4,0=56 4,1=55 4,2=53 4,3=51 4,4=50 4,5=48 4,6=46 4,7=44 4,8=42 4,9=40
            5,0=38 5,1=36 5,2=34 5,3=32 5,4=30 5,5=25 5,6=20 5,7=15 5,8=10 5,9=5
            6,0=0
        """
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

        val ihk = generator.getGradeScales().single { it.id == "builtin-10" }

        assertEquals("IHK", ihk.gradeScaleName)
        assertEquals(51, limits.size)
        assertEquals(limits, ihk.grades.map { "${it.namedGrade}=${(it.percentage * 100).roundToInt()}" })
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
