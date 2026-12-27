package de.felixlf.gradingscale2.entities.release

/**
 * The release switch for accounts, sync and sharing: version 2.0 ships without them. While it is off, nothing of them may
 * be reachable, so every new entry point to them (screen, button, menu item, background work) asks here first.
 */
data class AccountFeatures(val isEnabled: Boolean)
