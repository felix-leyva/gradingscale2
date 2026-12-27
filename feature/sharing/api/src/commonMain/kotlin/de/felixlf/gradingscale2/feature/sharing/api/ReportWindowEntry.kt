package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType

/** Sheet or dialog to report the shared item [ShareId]. It closes by itself once the report has arrived. */
fun interface ReportWindowEntry {
    @Composable
    operator fun invoke(id: ShareId, type: SharedType, onDismiss: () -> Unit)
}
