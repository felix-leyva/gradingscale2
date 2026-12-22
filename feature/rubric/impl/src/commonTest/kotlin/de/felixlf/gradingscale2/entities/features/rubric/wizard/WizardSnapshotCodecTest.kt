package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.writtenSession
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
    private val encoded = assertNotNull(WizardSnapshotCodec.encode(snapshot))

    @Test
    fun codec_roundTripKeepsEverything() {
        assertEquals(snapshot, WizardSnapshotCodec.decode(encoded))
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
