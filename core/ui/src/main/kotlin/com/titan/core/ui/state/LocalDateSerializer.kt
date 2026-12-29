package com.titan.core.ui.state

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

/**
 * A [LocalDate] in saved screen state, as its epoch day. Nothing persisted long-term uses this — the database stores
 * instants as epoch millis (PERSISTENCE.md) and the export envelope has its own spelling.
 */
object LocalDateSerializer : KSerializer<LocalDate> {

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.titan.LocalDate", PrimitiveKind.LONG)

    override fun serialize(
        encoder: Encoder,
        value: LocalDate,
    ) = encoder.encodeLong(value.toEpochDay())

    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.ofEpochDay(decoder.decodeLong())
}
