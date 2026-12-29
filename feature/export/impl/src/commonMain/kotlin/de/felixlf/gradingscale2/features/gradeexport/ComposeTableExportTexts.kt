package de.felixlf.gradingscale2.features.gradeexport

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_copied
import de.felixlf.gradingscale2.core.ui.resources.export_download_started
import de.felixlf.gradingscale2.core.ui.resources.export_saved
import de.felixlf.gradingscale2.entities.features.gradeexport.TableExportTexts
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf

internal class ComposeTableExportTexts : TableExportTexts {
    override val fileSaved: UiText = uiTextOf(Res.string.export_saved)
    override val downloadStarted: UiText = uiTextOf(Res.string.export_download_started)
    override val tableCopied: UiText = uiTextOf(Res.string.export_copied)
}
