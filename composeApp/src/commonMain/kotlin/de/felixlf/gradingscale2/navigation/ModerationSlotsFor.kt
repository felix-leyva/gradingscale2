package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ModerationSlots
import de.felixlf.gradingscale2.feature.importer.api.PreviewedShare
import de.felixlf.gradingscale2.feature.sharing.api.BlockQuestionEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationMenuEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.feature.sharing.api.PersonReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import org.koin.compose.koinInject

/** What the preview of a shared item may open to report, hide and block (#298), or null in a build that offers no sharing. */
@Composable
internal fun moderationSlotsFor(): ModerationSlots? {
    if (!koinInject<SharingAvailability>().isAvailable) return null
    val report = koinInject<ReportWindowEntry>()
    val menu = koinInject<ModerationMenuEntry>()
    val personReport = koinInject<PersonReportWindowEntry>()
    val blockQuestion = koinInject<BlockQuestionEntry>()
    // A code which is none was not taken from a preview: then there is nothing to show.
    return remember(report, menu, personReport, blockQuestion) {
        ModerationSlots(
            reportWindow = { part, shareId, onDismiss -> ShareId.parseOrNull(shareId)?.let { report(it, part.sharedType, onDismiss) } },
            menu = { share, expanded, onDismiss, onReportItem, onHide, onReportPerson, onBlock ->
                share.targetOrNull()?.let { menu(it, expanded, onDismiss, onReportItem, onHide, onReportPerson, onBlock) }
            },
            personReportWindow = { share, onDismiss -> share.targetOrNull()?.let { personReport(it, onDismiss) } },
            blockQuestion = { share, onBlock, onDismiss -> share.targetOrNull()?.let { blockQuestion(it, onBlock, onDismiss) } },
        )
    }
}

private fun PreviewedShare.targetOrNull(): ModerationTarget? {
    val id = ShareId.parseOrNull(shareId) ?: return null
    val by = SharerCode.parseOrNull(sharerCode) ?: return null
    return ModerationTarget(id, part.sharedType, by, sharedBy, name)
}

private val ImportPart.sharedType: SharedType
    get() = when (this) {
        ImportPart.GradeScales -> SharedType.GradeScales
        ImportPart.Rubrics -> SharedType.Rubrics
    }
