package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.writtenSession
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WizardSnapshotCodecTest {
    private val snapshot = writtenSession(step = WizardStep.Review).let { WizardSnapshot(it.draft, it.step) }
    private val scaleWithManyGrades = GradeScale(
        id = "many",
        gradeScaleName = "A scale with 51 grades",
        totalPoints = 50.0,
        grades = (0..50).map { points ->
            Grade(
                namedGrade = "$points",
                percentage = points / 50.0,
                idOfGradeScale = "many",
                nameOfScale = "A scale with 51 grades",
                uuid = "0f8fad5b-d9cb-469f-a165-7086772895$points",
            )
        }.toPersistentList(),
    )
    private val encoded = assertNotNull(WizardSnapshotCodec.encode(snapshot))

    @Test
    fun codec_roundTripKeepsEverything() {
        assertEquals(snapshot, WizardSnapshotCodec.decode(encoded))
    }

    @Test
    fun codec_roundTripKeepsTheScales() {
        val fixed = snapshot.copy(fixedScale = WizardTestFixtures.kmk, carryOverFrom = WizardTestFixtures.grundschule)

        assertEquals(fixed, WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(fixed))))
    }

    /** Written by the app before the wizard fixed its scale. */
    @Test
    fun codec_readsAStateWithoutTheFixedScale() {
        val old = """{"draft":{"rubric":{"id":"","name":"Essay","gradeScaleId":"","criteria":[]}},"step":"Criteria"}"""

        val restored = assertNotNull(WizardSnapshotCodec.decode(old))

        assertEquals("Essay", restored.draft.rubric.name)
        assertEquals(WizardStep.Criteria, restored.step)
        assertNull(restored.fixedScale)
        assertNull(restored.carryOverFrom)
    }

    @Test
    fun codec_keepsTheDescriptorsUpToTheLimit() {
        val atLimit = snapshot.withEncodedLength(100_000)

        assertEquals(atLimit, WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(atLimit))))
    }

    @Test
    fun codec_aboveTheLimitLeavesOutOnlyTheDescriptors() {
        val tooLong = snapshot.withEncodedLength(100_001)

        val result = assertNotNull(WizardSnapshotCodec.encode(tooLong))

        assertTrue(result.length < 100_000)
        assertEquals(tooLong.withRubric { it.copy(descriptors = persistentListOf()) }, WizardSnapshotCodec.decode(result))
    }

    /** The copy of the scale must not push out anything the teacher wrote and that fits without it. */
    @Test
    fun codec_leavesOutTheScaleBeforeTheDescriptors() {
        val written = snapshot.withEncodedLength(100_000)
        val withScale = written.copy(fixedScale = scaleWithManyGrades)

        assertEquals(written, WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(withScale))))
    }

    @Test
    fun codec_keepsTheScaleUpToTheLimitAndThenOnlyItsId() {
        val proposed = snapshot.withRubric { it.copy(gradeScaleId = "") }.copy(fixedScale = scaleWithManyGrades)
        val atLimit = proposed.withEncodedLength(100_000)
        val tooLong = proposed.withEncodedLength(100_001)

        assertEquals(atLimit, WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(atLimit))))
        assertEquals(
            tooLong.withRubric { it.copy(gradeScaleId = scaleWithManyGrades.id) }.copy(fixedScale = null),
            WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(tooLong))),
        )
    }

    @Test
    fun codec_withoutDescriptorsTheScaleIsKeptWhenItFits() {
        val tooLong = snapshot.withEncodedLength(100_001).copy(fixedScale = scaleWithManyGrades)

        val expected = tooLong.withRubric { it.copy(descriptors = persistentListOf()) }
        assertEquals(expected, WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(tooLong))))
    }

    @Test
    fun codec_aLongNameThatFitsWithoutTheScaleIsKept() {
        val withoutDescriptors = snapshot.withRubric { it.copy(descriptors = persistentListOf()) }
        val missing = 100_000 - Json.encodeToString(withoutDescriptors).length
        val longName = withoutDescriptors.withRubric { it.copy(name = it.name + "x".repeat(missing)) }

        val encoded = assertNotNull(WizardSnapshotCodec.encode(longName.copy(fixedScale = scaleWithManyGrades)))

        assertEquals(longName, WizardSnapshotCodec.decode(encoded))
    }

    @Test
    fun codec_leavesOutAlsoTheScaleIdWhenOnlyItIsTooMuch() {
        val written = snapshot.withRubric { it.copy(gradeScaleId = "") }.withEncodedLength(100_000)

        val encoded = assertNotNull(WizardSnapshotCodec.encode(written.copy(fixedScale = scaleWithManyGrades)))

        assertEquals(written, WizardSnapshotCodec.decode(encoded))
    }

    @Test
    fun codec_leavesOutDescriptorsAndScaleForALongName() {
        val withoutDescriptors = snapshot.withRubric { it.copy(descriptors = persistentListOf()) }
        val missing = 100_000 - Json.encodeToString(withoutDescriptors).length
        val longName = snapshot.withRubric { it.copy(name = it.name + "x".repeat(missing)) }

        val encoded = assertNotNull(WizardSnapshotCodec.encode(longName.copy(fixedScale = scaleWithManyGrades)))

        assertEquals(longName.withRubric { it.copy(descriptors = persistentListOf()) }, WizardSnapshotCodec.decode(encoded))
    }

    @Test
    fun codec_savesNothingWhenEvenTheRestIsAboveTheLimit() {
        val withoutDescriptors = snapshot.withRubric { it.copy(descriptors = persistentListOf()) }
        val missing = 100_000 - Json.encodeToString(withoutDescriptors).length
        fun withLongerName(count: Int) = snapshot.withRubric { it.copy(name = it.name + "x".repeat(count)) }

        assertEquals(100_000, WizardSnapshotCodec.encode(withLongerName(missing))?.length)
        assertNull(WizardSnapshotCodec.encode(withLongerName(missing + 1)))
    }

    @Test
    fun codec_unreadableTextsGiveNull() {
        val unreadable = mapOf(
            "no JSON" to "{",
            "empty" to "",
            "other content" to "{}",
            "unknown step" to encoded.replace("\"Review\"", "\"Summary\""),
            "weights that no rubric can have" to encoded.replace("\"weight\":0.4", "\"weight\":0.9"),
        )
        unreadable.forEach { (reason, text) ->
            assertTrue(text != encoded, reason)
            assertNull(WizardSnapshotCodec.decode(text), reason)
        }
    }

    /** Lengthens the last descriptor until the JSON has exactly [length] characters. */
    private fun WizardSnapshot.withEncodedLength(length: Int): WizardSnapshot {
        val missing = length - Json.encodeToString(this).length
        val result = withRubric { rubric -> rubric.copy(descriptors = rubric.descriptors.lengthenLast(missing)) }
        assertEquals(length, Json.encodeToString(result).length)
        return result
    }

    private fun PersistentList<Descriptor>.lengthenLast(count: Int): PersistentList<Descriptor> =
        mapIndexed { index, descriptor ->
            if (index == lastIndex) descriptor.copy(text = descriptor.text + "x".repeat(count)) else descriptor
        }.toPersistentList()

    private fun WizardSnapshot.withRubric(change: (Rubric) -> Rubric): WizardSnapshot =
        copy(draft = draft.copy(rubric = change(draft.rubric)))
}
