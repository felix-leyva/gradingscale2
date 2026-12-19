package de.felixlf.gradingscale2.uicomponents.rubric

/** Grade: serif text on a primaryContainer circle. Ramp: text on a rounded square in levelRampColor(index). */
sealed interface LevelBadgeStyle {
    data object Grade : LevelBadgeStyle

    data class Ramp(val rampIndex: Int) : LevelBadgeStyle
}
