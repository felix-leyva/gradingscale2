package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.sync.SyncFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class SharedPayloadCodecTest {
    private val scalePayload = SharedPayloadCodec.encode(SharingFixtures.scaleContent)
    private val rubricPayload = SharedPayloadCodec.encode(SharingFixtures.rubricContent)

    private fun readScale(payload: String) = SharedPayloadCodec.decode(SharedType.GradeScales, payload)

    private fun readRubric(payload: String) = SharedPayloadCodec.decode(SharedType.Rubrics, payload)

    /** A payload which really differs from the good one, so that a test cannot pass on a replacement that missed. */
    private fun String.changed(from: String, to: String): String = replace(from, to).also { assertNotEquals(this, it, from) }

    @Test
    fun what_is_written_reads_back_the_same() {
        val withoutDescriptors = SharingFixtures.rubricContent.copy(
            rubric = SharingFixtures.customRubric.copy(descriptors = persistentListOf()),
            scaleShareId = null,
        )

        assertEquals(SharingFixtures.scaleContent, readScale(scalePayload))
        listOf(SharingFixtures.rubricContent, SharingFixtures.onePerGradeContent, withoutDescriptors).forEach {
            assertEquals(it, readRubric(SharedPayloadCodec.encode(it)))
        }
    }

    @Test
    fun a_text_of_a_criterion_which_has_parts_is_not_shared() {
        val withStaleText = SharingFixtures.customRubric.copy(
            descriptors = (SharingFixtures.customRubric.descriptors + Descriptor("r-1", "c-vocab", "cl-1", "old")).toPersistentList(),
        )

        assertEquals(rubricPayload, SharedPayloadCodec.encode(SharingFixtures.rubricContent.copy(rubric = withStaleText)))
    }

    @Test
    fun unknown_fields_are_ignored() {
        val payload = scalePayload.changed("\"totalPoints\"", "\"colour\":\"red\",\"totalPoints\"")

        assertEquals(SharingFixtures.scaleContent, readScale(payload))
    }

    @Test
    fun a_damaged_scale_is_not_read() {
        listOf(
            "not json",
            "{}",
            "[]",
            scalePayload.changed("\"totalPoints\":100.0", "\"totalPoints\":0.0"),
            scalePayload.changed("\"totalPoints\":100.0", "\"totalPoints\":NaN"),
            scalePayload.changed("\"percentage\":0.875", "\"percentage\":1.5"),
            scalePayload.changed("grade-6", "grade-1"),
            scalePayload.changed("grade-6", " "),
            SharedPayloadCodec.encode(SharedContent.Scale(SharingFixtures.scale.copy(grades = persistentListOf()))),
        ).forEach { assertNull(readScale(it), it) }
    }

    @Test
    fun a_damaged_rubric_is_not_read() {
        val draft = SharingFixtures.rubricContent.copy(rubric = SharingFixtures.customRubric.copy(isDraft = true))
        val empty = SharingFixtures.rubricContent.copy(
            rubric = SharingFixtures.customRubric.copy(criteria = persistentListOf(), descriptors = persistentListOf()),
        )

        listOf(
            scalePayload,
            SharedPayloadCodec.encode(draft),
            SharedPayloadCodec.encode(empty),
            rubricPayload.changed("\"gradeScaleId\":\"de-1-6\"", "\"gradeScaleId\":\"other\""),
            rubricPayload.changed("\"startPercent\":0.0", "\"startPercent\":0.9"),
            rubricPayload.changed("\"weight\":0.4", "\"weight\":0.7"),
            rubricPayload.changed("\"id\":\"c-choice\"", "\"id\":\"c-range\""),
            rubricPayload.changed("\"levelMode\":\"CUSTOM\"", "\"levelMode\":\"FUTURE\""),
            // Levels of a deleted scale: a share always carries its scale, so it has none.
            SharedPayloadCodec.encode(SharingFixtures.onePerGradeContent)
                .changed("\"levels\":[]", "\"levels\":[{\"id\":\"z\",\"name\":\"q\",\"startPercent\":-5e300}]"),
        ).forEach { assertNull(readRubric(it), it) }
    }

    @Test
    fun a_one_per_grade_rubric_with_texts_of_another_scale_is_not_read() {
        val foreign = SharingFixtures.onePerGradeContent.copy(
            rubric = SharingFixtures.onePerGradeRubric.copy(
                descriptors = persistentListOf(Descriptor("r-1", "c-exec", "grade-of-another", "Fluent")),
            ),
        )

        assertNull(readRubric(SharedPayloadCodec.encode(foreign)))
    }

    @Test
    fun a_source_which_is_no_share_id_is_dropped() {
        val payload = rubricPayload.changed("AAAAAAAAAAAAAAAAAAAAAA", "not an id")

        assertEquals(SharingFixtures.rubricContent.copy(scaleShareId = null), readRubric(payload))
    }

    @Test
    fun the_sync_fixture_rubric_is_in_the_written_form() {
        assertEquals(SyncFixtures.rubric, (readRubric(rubricPayload) as SharedContent.RubricWithScale).rubric)
    }
}
