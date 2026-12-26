package de.felixlf.gradingscale2.db

/** What the web app does before it may use any DAO. */
interface WebDatabaseOpener {
    /**
     * Takes the one-tab lock, checks storage, opens the database and copies the localStorage data once. The driver is
     * not created before the lock: its worker belongs to the tab that owns the database. [onOpenElsewhere] is called
     * once if this tab has to wait. [onLockAcquired] is called once when this tab holds the lock, so that a waiting
     * message does not stay up while the database is opened and copied; it is not called if the browser refuses the lock.
     */
    suspend fun open(onOpenElsewhere: () -> Unit, onLockAcquired: () -> Unit): WebDatabaseState
}
