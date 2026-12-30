package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.RubricPart
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals

class OtherDeviceNoteTest {
    private val first = OtherDeviceNote("Windows", persistentSetOf(RubricPart.Criteria), isCombined = false, noticeIds = persistentSetOf(1))
    private val second = OtherDeviceNote("Windows", persistentSetOf(RubricPart.Name), isCombined = true, noticeIds = persistentSetOf(2))

    @Test
    fun twoNotes_nameAllParts_andConfirmBothEntries() {
        val both = OtherDeviceNote(
            deviceName = "Windows",
            parts = persistentSetOf(RubricPart.Criteria, RubricPart.Name),
            isCombined = true,
            noticeIds = persistentSetOf(1, 2),
        )

        assertEquals(both, first + second)
        assertEquals(both, second + first)
    }

    @Test
    fun twoDevices_areNotNamed() = assertEquals(null, (first + second.copy(deviceName = "Pixel 8")).deviceName)
}
