package de.felixlf.gradingscale2.entities.settings

/** What the teacher set for the calculations of this device. A device that never chose calculates as before #397. */
data class CalculationSettings(val chosenGrade: ChosenGradePercentage = ChosenGradePercentage.Lowest)
