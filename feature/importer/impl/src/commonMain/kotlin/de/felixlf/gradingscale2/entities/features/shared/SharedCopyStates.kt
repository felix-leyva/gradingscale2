package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.OwnScales
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedScaleMatch
import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlinx.collections.immutable.toImmutableMap

/** What a preview says about the teacher's own items. */
internal object SharedCopyStates {
    fun of(id: ShareId, content: SharedContent, own: OwnItems, progress: ImportProgress?): SharedCopyState {
        val latest = own.imported
            .filter { it.type == content.type && it.shareId == id.value }
            .maxByOrNull { it.importedAt ?: 0L }
            ?.let { OwnCopy(it.itemId, it.importedAt) }
        val sources = own.imported.filter { it.type == SharedType.GradeScales }.associate { it.itemId to it.shareId }
        val scales = OwnScales(own.scales, sources.toImmutableMap())
        val running = progress?.takeIf { it.id == id }
        return SharedCopyState(
            own = latest ?: (content as? SharedContent.Scale)
                ?.let { SharedScaleMatch.identicalScale(it.scale, scales) }
                ?.let { OwnCopy(it.id, importedAt = null) },
            reusesScale = content is SharedContent.RubricWithScale &&
                SharedScaleMatch.reusableScale(content, id, scales) != null,
            isImporting = running is ImportProgress.Running,
            error = (running as? ImportProgress.Failed)?.error,
        )
    }
}
