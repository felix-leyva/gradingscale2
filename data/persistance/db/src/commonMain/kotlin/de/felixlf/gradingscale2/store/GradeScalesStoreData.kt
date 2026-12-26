package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Wrapper class for storing grade scales in KStore.
 * This class properly handles serialization of ImmutableList.
 * [damagedGradeScales] are the stored scales that cannot be read, see [DamagedItemsSerializer].
 */
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = GradeScalesStoreDataSerializer::class)
data class GradeScalesStoreData(
    @Serializable(with = PersistentListSerializer::class)
    val gradeScales: PersistentList<GradeScale>,
    @Serializable(with = PersistentListSerializer::class)
    val damagedGradeScales: PersistentList<JsonElement> = persistentListOf(),
)
