package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.PreviewedShare

internal val SharedType.part: ImportPart
    get() = when (this) {
        SharedType.GradeScales -> ImportPart.GradeScales
        SharedType.Rubrics -> ImportPart.Rubrics
    }

internal val ImportPart.type: SharedType
    get() = when (this) {
        ImportPart.GradeScales -> SharedType.GradeScales
        ImportPart.Rubrics -> SharedType.Rubrics
    }

internal fun SharedPreviewState.Shown.asPreviewedShare() =
    PreviewedShare(preview.type.part, id.value, by.value, preview.sharedBy, preview.name)
