package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen

/** What a screen needs of the app's help marks: to say where its elements are, and to show the marks again. */
@Stable
interface CoachMarks {
    val anchors: CoachMarkAnchors

    fun replay(screen: CoachMarkScreen)
}
