package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.ImmutableList

/** The stored rows of every exported table, as they were at one moment. */
data class DataSnapshot(
    val schemaVersion: Long,
    val tables: ImmutableList<ExportTable>,
)
