package de.felixlf.gradingscale2.entities.features.account.panel

import kotlin.time.Duration

/** The one card which says how sync stands. */
internal sealed interface PanelStateCard {
    /** [lastSyncedAgo] is null right after a start, when no round of this run has ended yet. */
    data class Synced(val lastSyncedAgo: Duration?) : PanelStateCard

    data class Syncing(val waitingChanges: Int) : PanelStateCard

    data class Offline(val waitingChanges: Int) : PanelStateCard

    /** Stopped on the server's side: it continues without the teacher. */
    data object Paused : PanelStateCard

    data class Expired(val waitingChanges: Int) : PanelStateCard

    data class UpdateNeeded(val waitingChanges: Int) : PanelStateCard

    data object EmailNotConfirmed : PanelStateCard

    /** The first sync has not been set up, for example while its question waits. */
    data object NotStarted : PanelStateCard

    /** Nothing syncs before the teacher accepts the terms for students' data, and only the teacher can go on. */
    data object TermsNotAccepted : PanelStateCard

    data object DeletionOpen : PanelStateCard
}
