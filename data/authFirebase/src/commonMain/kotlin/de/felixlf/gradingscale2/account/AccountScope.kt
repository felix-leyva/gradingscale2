package de.felixlf.gradingscale2.account

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

internal fun accountScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("accountScope"))
