package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import org.koin.compose.koinInject

/** The report window the preview of a shared item may open, or null in a build that offers no sharing. */
@Composable
internal fun reportWindowFor(): (@Composable (part: ImportPart, shareId: String, onDismiss: () -> Unit) -> Unit)? {
    if (!koinInject<SharingAvailability>().isAvailable) return null
    val reportWindow = koinInject<ReportWindowEntry>()
    return { part, shareId, onDismiss ->
        // A code which is none was not taken from a preview: there is nothing to report.
        ShareId.parseOrNull(shareId)?.let { reportWindow(it, part.sharedType, onDismiss) }
    }
}

private val ImportPart.sharedType: SharedType
    get() = when (this) {
        ImportPart.GradeScales -> SharedType.GradeScales
        ImportPart.Rubrics -> SharedType.Rubrics
    }
