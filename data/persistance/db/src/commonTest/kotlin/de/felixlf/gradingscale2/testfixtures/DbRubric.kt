package de.felixlf.gradingscale2.testfixtures

import de.felixlf.gradingscale2.Rubric

/** A stored rubric row. The columns that no model has get values which a mapper must not trip over. */
internal fun dbRubric(
    id: String,
    name: String,
    subject: String?,
    gradeScaleId: String,
    levelModeType: String,
    isDraft: Long,
): Rubric = Rubric(
    id = id,
    name = name,
    subject = subject,
    grade_scale_id = gradeScaleId,
    level_mode_type = levelModeType,
    is_draft = isDraft,
    sort_key = 7L,
    source_share_id = "share-1",
)
