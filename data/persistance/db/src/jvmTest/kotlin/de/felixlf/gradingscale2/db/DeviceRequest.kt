package de.felixlf.gradingscale2.db

import kotlin.time.Duration

/** [name]: one of [StoppableTransport]. [at]: virtual time since the start of the test. */
internal data class DeviceRequest(val name: String, val at: Duration)
