package de.felixlf.gradingscale2.navigation

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Stores a tab as [SavedDestination], so a new tab order never restores another tab after an app update. */
internal object DestinationsSerializer : KSerializer<Destinations> {
    private val delegate = SavedDestination.serializer()

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Destinations) =
        encoder.encodeSerializableValue(delegate, SavedDestination.entries.first { it.destination == value })

    override fun deserialize(decoder: Decoder): Destinations = decoder.decodeSerializableValue(delegate).destination
}
