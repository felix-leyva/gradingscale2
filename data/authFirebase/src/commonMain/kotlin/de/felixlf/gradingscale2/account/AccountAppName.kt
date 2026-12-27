package de.felixlf.gradingscale2.account

/**
 * The account signs in on a Firebase app of its own: on the default app it would replace the anonymous user, and
 * signing out would then create a new uid and lose the hand-over of anonymous shares.
 */
internal const val ACCOUNT_APP_NAME = "account"
