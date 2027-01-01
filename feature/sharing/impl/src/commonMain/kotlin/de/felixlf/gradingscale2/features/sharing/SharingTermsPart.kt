package de.felixlf.gradingscale2.features.sharing

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_terms_link
import de.felixlf.gradingscale2.core.ui.resources.sharing_terms_link
import org.jetbrains.compose.resources.StringResource

/** Where a window leads on the page. The report goes past the rules, straight to what the email has to say. */
internal enum class SharingTermsPart(val text: StringResource, val anchor: String) {
    Rules(Res.string.sharing_terms_link, ""),
    Report(Res.string.report_terms_link, "report-"),
}
