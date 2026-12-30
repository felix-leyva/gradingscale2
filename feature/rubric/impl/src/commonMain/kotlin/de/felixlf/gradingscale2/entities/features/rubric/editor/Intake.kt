package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric

/** One look of [OtherDeviceIntake]: [edited] and [combined] belong to [draft], the working copy at the end of the read. */
internal class Intake(
    val draft: RubricDraft,
    val edited: Rubric,
    val combined: CombinedRubric,
    val hadUnsaved: Boolean,
    isTyping: Boolean,
) {
    /** Storage has the part of the other device now, and no write is waiting that would bring the typed one back. */
    val keptTyping: Boolean = isTyping && !hadUnsaved && combined.report.overruled.isNotEmpty()
}
