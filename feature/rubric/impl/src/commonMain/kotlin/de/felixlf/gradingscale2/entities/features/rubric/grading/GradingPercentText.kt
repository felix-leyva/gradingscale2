package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.utils.fractionToPercentText

/** Calculation-sheet points ("= 27.6"): half up, because no grade is attached to them (OQ-13). */
internal fun Double.pointsText(): String = fractionToPercentText()
