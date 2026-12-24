package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.compositionLocalOf

/** What lies below an evaluation, the one screen that can be opened from more than one place. */
enum class BackTarget {
    Evaluations,
    Classes,
    Class,
}

/**
 * Lets a Back arrow say where it really leads. Only the navigation knows it, and only until every screen has one fixed
 * parent (issue #68, part 9a); a local, so the screens' public entries do not change twice. Null = the usual parent.
 */
val LocalBackTarget = compositionLocalOf<BackTarget?> { null }
