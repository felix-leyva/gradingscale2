package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Null where no app stands around the screen (previews, tests of one screen): the marked elements then do nothing. */
val LocalCoachMarks: ProvidableCompositionLocal<CoachMarks?> = staticCompositionLocalOf { null }
