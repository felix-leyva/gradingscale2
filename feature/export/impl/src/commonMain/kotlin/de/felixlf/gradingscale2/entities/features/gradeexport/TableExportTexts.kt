package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.uimodel.UiText

/** Snackbar texts, so that the logic knows no string resources. */
internal interface TableExportTexts {
    val fileSaved: UiText
    val downloadStarted: UiText
    val tableCopied: UiText
}
