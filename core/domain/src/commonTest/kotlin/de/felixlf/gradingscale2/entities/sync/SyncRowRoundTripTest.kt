package de.felixlf.gradingscale2.entities.sync

import arrow.core.right
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncRowRoundTripTest {

    private fun readBack(item: SyncItem): ServerRow? {
        val row = SyncFixtures.encoded(item)
        return SyncRowDecoder.decode(row.key, SyncFixtures.serverRow(row)).getOrNull()
    }

    @Test
    fun every_collection_reads_back_the_same_item() {
        assertEquals(SyncCollectionType.entries, SyncFixtures.allItems.map { it.key.collection })
        SyncFixtures.allItems.forEach { assertEquals(it.right(), readBack(it)?.content) }
    }

    @Test
    fun empty_and_unusual_values_survive() {
        SyncFixtures.variations.forEach { assertEquals(it.right(), readBack(it)?.content) }
    }

    @Test
    fun keeps_the_envelope() {
        val row = SyncFixtures.encoded(SyncFixtures.student)

        val read = SyncRowDecoder.decode(row.key, SyncFixtures.serverRow(row)).getOrNull()

        assertEquals(
            ServerRow(
                rowKey = "students~e1!2Fs0",
                schema = 1,
                rev = 1,
                updatedAt = 1_782_500_000_000,
                deletedAt = null,
                by = "device-1",
                content = SyncFixtures.student.right(),
                source = SyncFixtures.serverRow(row),
            ),
            read,
        )
    }

    @Test
    fun writes_descriptors_as_the_database_keeps_them() {
        val messy = SyncFixtures.rubric.copy(
            descriptors = (
                listOf(
                    Descriptor("other", "c-range", "cl-1", "overwritten"),
                    Descriptor("r-1", "c-vocab", "cl-1", "not a leaf"),
                    Descriptor("r-1", "gone", "cl-1", "no such criterion"),
                ) + SyncFixtures.rubric.descriptors.reversed().map { it.copy(rubricId = "other") } +
                    Descriptor("other", "c-exec", "cl-1", "Fluent")
                ).toPersistentList(),
        )

        assertEquals(SyncFixtures.rubricItem().right(), readBack(SyncFixtures.rubricItem(messy))?.content)
    }

    @Test
    fun drops_deleted_scale_levels_of_a_custom_rubric() {
        val leftover = SyncFixtures.rubric.copy(deletedScaleLevels = persistentListOf(CustomLevel("grade-1", "1", 0.5)))

        assertEquals(SyncFixtures.rubricItem().right(), readBack(SyncFixtures.rubricItem(leftover))?.content)
    }
}
