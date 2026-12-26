package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.serialization.ExperimentalSerializationApi

@OptIn(ExperimentalSerializationApi::class)
internal object GradeScalesStoreDataSerializer : DamagedItemsSerializer<GradeScalesStoreData>(
    generatedSerializer = GradeScalesStoreData.generatedSerializer(),
    itemSerializer = GradeScale.serializer(),
    itemsKey = "gradeScales",
    damagedKey = "damagedGradeScales",
)
