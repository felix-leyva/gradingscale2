package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What the teacher is typing (#372). The auto-save stores each pause in typing, and sync soon sends it, so storage alone cannot
 * tell a half-typed name from one that was finished long ago: another device's change of it would replace the field below the
 * fingers. Here a part counts as typed until [windowMillis] after its last change, whether it was saved or not.
 *
 * The time has an end on purpose: a name that was left alone has to take over later changes, and two teachers who type in
 * the same field overwrite each other in storage no longer than this. Confined to the UIModel's single-threaded dispatcher.
 */
internal class RecentTyping(private val scope: CoroutineScope, private val windowMillis: Long) {
    /** The rubric before each edit of the last [windowMillis], as a save would write it. Oldest first. */
    private var versionsBefore = persistentListOf<Rubric>()

    fun typed(before: Rubric) {
        versionsBefore = versionsBefore.adding(before)
        scope.launch {
            delay(windowMillis)
            versionsBefore = versionsBefore.removingAt(0)
        }
    }

    /** The working copy changed without typing: what was taken over must not look typed. */
    fun changedOtherwise(from: Rubric, to: Rubric) {
        versionsBefore = versionsBefore.map { version -> version.withChanges(from, to) }.toPersistentList()
    }

    /**
     * [base], but with an older version of every part that was typed just now, so that a merge of [edited] sees it as changed. All
     * versions are looked at, not only the oldest: a letter typed and deleted again is typing too.
     */
    fun baseBeforeTyping(base: Rubric, edited: Rubric): Rubric =
        versionsBefore.fold(base) { found, version -> found.withChanges(from = edited, to = version) }

    /** The parts in which this is like [from] become those of [to]; the others stay. No scales: only texts of other levels go. */
    private fun Rubric.withChanges(from: Rubric, to: Rubric): Rubric =
        RubricThreeWayMerge.merge(base = from, local = this, server = to, gradeScales = persistentListOf())
}
