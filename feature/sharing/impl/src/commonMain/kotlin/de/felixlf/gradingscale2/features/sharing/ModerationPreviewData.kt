package de.felixlf.gradingscale2.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget

/** The item of the approved screens. */
internal object ModerationPreviewData {
    val rubric = ModerationTarget(
        id = MySharedPreviewData.waiting.id,
        type = SharedType.Rubrics,
        by = checkNotNull(SharerCode.parseOrNull("CCCCCCCCCCCCCCCCCCCCCC")),
        sharedBy = "R. Klein",
        name = "Oral exam, year 9",
    )

    val unnamedScale = rubric.copy(type = SharedType.GradeScales, sharedBy = null, name = "Points scale")
}
