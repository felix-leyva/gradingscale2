package de.felixlf.gradingscale2.entities.features.rubric.wizard

import arrow.core.Either
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json

/** The text kept in Android's saved state. It lives only until the wizard is reopened, so it needs no migration. */
internal object WizardSnapshotCodec {
    /** About 200 KB in memory; Android can crash when the saved state of the whole app comes near 1 MB. */
    private const val MAX_LENGTH = 100_000

    /**
     * Above the limit the descriptors, by far the longest part, are left out so that the rest still comes back. Null
     * when even the rest is too long, for example after a huge text was pasted as the name.
     */
    fun encode(snapshot: WizardSnapshot): String? =
        encodeWithinLimit(snapshot) ?: encodeWithinLimit(snapshot.withoutDescriptors())

    /** Null when [text] cannot be read, for example because an update of the app changed the format. */
    fun decode(text: String): WizardSnapshot? = Either.catch { Json.decodeFromString<WizardSnapshot>(text) }.getOrNull()

    private fun encodeWithinLimit(snapshot: WizardSnapshot): String? =
        Json.encodeToString(snapshot).takeIf { it.length <= MAX_LENGTH }

    private fun WizardSnapshot.withoutDescriptors(): WizardSnapshot =
        copy(draft = draft.copy(rubric = draft.rubric.copy(descriptors = persistentListOf())))
}
