package de.felixlf.gradingscale2.entities.sync.transport

data class ServerSyncConfig(
    val pushEnabled: Boolean,
    val minWriteSchema: Int?,
    val minReadSchema: Int?,
)
