package de.felixlf.gradingscale2.entities.features.classes.addstudents

import kotlinx.collections.immutable.ImmutableList

/**
 * One concept for both tabs (paste Existing rows and Other classes candidates): a student's other classes. Active
 * classes except the open one; else only archived ones; else none. Each UI picks its own wording and separator.
 */
internal sealed interface StudentClassesLine {
    /** Other active classes, in ClassRef order (canvas classesOf). */
    data class Active(val names: ImmutableList<String>) : StudentClassesLine

    /**
     * In archived classes only ("Only in 8b · 2025/26"). Archived names already contain " · ", so several are always
     * joined with ", " on both tabs.
     */
    data class OnlyArchived(val names: ImmutableList<String>) : StudentClassesLine

    data object None : StudentClassesLine
}
