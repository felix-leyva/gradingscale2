package de.felixlf.gradingscale2.entities.features.rubric.editor

import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow

/** What the open editor asks sync for (#122). */
internal interface EditorSync {
    /** False: the editor neither listens nor reads its rubric again. */
    val isOn: Boolean

    /** The ids of the devices whose changes a pull stored. Nothing is replayed: collect before the first read of the rubric. */
    fun changesOf(rubricId: String): Flow<String>

    /** The entries "was changed on two devices" about the rubric that nobody has confirmed yet. */
    suspend fun combinedNotices(rubricId: String): ImmutableSet<Long>

    /** Null: say "another device". */
    suspend fun deviceName(deviceId: String): String?

    suspend fun confirmNotices(ids: Set<Long>)
}
