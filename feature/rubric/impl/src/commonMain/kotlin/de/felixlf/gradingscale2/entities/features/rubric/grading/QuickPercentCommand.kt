package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.QuickPercent

/**
 * What a tap on a quick button does, the same for the level sheet and the desktop grid: the selected one removes the
 * grade. The level from before does not come back, because it is not stored.
 */
internal fun quickPercentCommand(criterionId: String, selected: QuickPercent?, tapped: QuickPercent): GradeStudentCommand =
    if (tapped == selected) {
        GradeStudentCommand.ClearGrade(criterionId)
    } else {
        GradeStudentCommand.SetQuickPercent(criterionId, tapped)
    }
