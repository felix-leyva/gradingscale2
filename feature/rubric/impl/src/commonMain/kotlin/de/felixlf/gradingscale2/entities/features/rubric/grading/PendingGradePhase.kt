package de.felixlf.gradingscale2.entities.features.rubric.grading

/** Lifecycle of one write as the screen sees it: only being observed in the results (= no entry) ends "saving". */
internal enum class PendingGradePhase { InFlight, Written, Failed }
