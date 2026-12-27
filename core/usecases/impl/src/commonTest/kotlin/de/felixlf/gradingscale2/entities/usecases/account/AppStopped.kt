package de.felixlf.gradingscale2.entities.usecases.account

import kotlinx.coroutines.CancellationException

/** The process ended. A cancellation, because nothing may catch it. */
internal class AppStopped : CancellationException("stopped")
