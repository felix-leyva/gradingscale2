package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.serialization.ExperimentalSerializationApi

@OptIn(ExperimentalSerializationApi::class)
internal object RubricStoreDataSerializer : DamagedItemsSerializer<RubricStoreData>(
    generatedSerializer = RubricStoreData.generatedSerializer(),
    itemSerializer = Rubric.serializer(),
    itemsKey = "rubrics",
    damagedKey = "damagedRubrics",
)
