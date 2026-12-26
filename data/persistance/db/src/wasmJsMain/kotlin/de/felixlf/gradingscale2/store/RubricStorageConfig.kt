package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.storage.StorageConfig
import kotlinx.serialization.json.Json

/**
 * Only the rubric store reads and writes NaN and ±∞: a non-finite stored grade (marked by CriterionGrade.isDamaged) would
 * otherwise move the whole store to its backup key, or fail every later save. The other stores keep the strict default
 * because WeightedGrade has no range check and would load such a value unnoticed.
 */
internal val rubricStorageConfig = StorageConfig(
    json = Json(StorageConfig.defaultJson) { allowSpecialFloatingPointValues = true },
)
