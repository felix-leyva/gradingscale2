package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale

/**
 * A deleted scale as [DeletedScaleRestore] rebuilt it. [isExact] false = its limits may differ from the deleted ones and the
 * teacher should check them: a copy of an older version is rounded to whole percents, and without any copy the shipped values
 * are all there is.
 */
data class RestorableScale(val scale: GradeScale, val isExact: Boolean)
