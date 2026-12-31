package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * What becomes of one unit: the rows of [removed] go and those of [put] are there afterwards. A key in both stays.
 * [known] are account rows to record although they may not be stored here; only rule 5 uses it, for a scale
 * no rubric there uses, and [ExampleSettling]: for an untouched example there that the one here replaces, and for a tombstone.
 */
internal class UnitChange(
    val removed: ImmutableList<RowKey> = persistentListOf(),
    val put: ImmutableList<SyncItem> = persistentListOf(),
    val known: ImmutableList<RowKey> = persistentListOf(),
)
