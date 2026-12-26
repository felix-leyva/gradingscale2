package de.felixlf.gradingscale2.db

/** What the web app does before it may use any DAO. */
interface WebDatabaseOpener {
    /**
     * Takes the one-tab lock, checks storage, opens the database and copies the localStorage data once. The driver is
     * not created before the lock: its worker belongs to the tab that owns the database. [onOpenElsewhere] is called
     * once if this tab has to wait.
     */
    suspend fun open(onOpenElsewhere: () -> Unit): WebDatabaseState
}
