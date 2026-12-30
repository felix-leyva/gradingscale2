package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.RubricPart
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

/**
 * The quiet note of an open editor: which [parts] it took over from another device. [deviceName] null: "another device".
 * [isCombined]: changes of both devices came together. [noticeIds]: the entries of "What sync changed" that say the same, so
 * that "OK" confirms them too.
 */
internal data class OtherDeviceNote(
    val deviceName: String?,
    val parts: ImmutableSet<RubricPart>,
    val isCombined: Boolean,
    val noticeIds: ImmutableSet<Long>,
) {
    /** One note for both, when [later] comes before this one was read. */
    operator fun plus(later: OtherDeviceNote): OtherDeviceNote = OtherDeviceNote(
        deviceName = deviceName.takeIf { it == later.deviceName },
        parts = (parts + later.parts).toImmutableSet(),
        isCombined = isCombined || later.isCombined,
        noticeIds = (noticeIds + later.noticeIds).toImmutableSet(),
    )
}
