package de.felixlf.gradingscale2.entities.features.rubric.wizard

import arrow.core.Either
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json

/** The text kept in Android's saved state. It lives only until the wizard is reopened, so it needs no migration. */
internal object WizardSnapshotCodec {
    /** About 200 KB in memory; Android can crash when the saved state of the whole app comes near 1 MB. */
    private const val MAX_LENGTH = 100_000

    /**
     * Above the limit the longest part that can be missed is left out: first the copies of the scales, which are not
     * the teacher's work, then the descriptors. Null when even the rest is too long, for example after a huge text was
     * pasted as the name.
     */
    fun encode(snapshot: WizardSnapshot): String? = sequenceOf(
        snapshot,
        snapshot.withScaleIdOnly(),
        snapshot.withoutScale(),
        snapshot.withoutDescriptors(),
        snapshot.withoutDescriptors().withoutScale(),
    ).firstNotNullOfOrNull(::encodeWithinLimit)

    /** Null when [text] cannot be read, for example because an update of the app changed the format. */
    fun decode(text: String): WizardSnapshot? = Either.catch { Json.decodeFromString<WizardSnapshot>(text) }.getOrNull()

    private fun encodeWithinLimit(snapshot: WizardSnapshot): String? =
        Json.encodeToString(snapshot).takeIf { it.length <= MAX_LENGTH }

    /**
     * The wizard still keeps its scale, and only asks for another one without carrying over if it is deleted meanwhile.
     * carryOverFrom goes together with fixedScale: a draft near the limit that ends between the pick of a scale and the
     * suggestion of its levels keeps its texts, but they are not mapped to the new scale.
     */
    private fun WizardSnapshot.withScaleIdOnly(): WizardSnapshot {
        val scaleId = draft.rubric.gradeScaleId.ifEmpty { fixedScale?.id.orEmpty() }
        return withoutScale().copy(draft = draft.copy(rubric = draft.rubric.copy(gradeScaleId = scaleId)))
    }

    private fun WizardSnapshot.withoutScale(): WizardSnapshot = copy(fixedScale = null, carryOverFrom = null)

    private fun WizardSnapshot.withoutDescriptors(): WizardSnapshot =
        copy(draft = draft.copy(rubric = draft.rubric.copy(descriptors = persistentListOf())))
}
