package com.iptvmaster.app.core.network.serializer

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

object FlexibleLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLong", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long {
        return parseFlexibleLong(decoder) ?: 0L
    }
}

object FlexibleNullableLongSerializer : KSerializer<Long?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleNullableLong", PrimitiveKind.LONG).nullable

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Long?) {
        if (value == null) encoder.encodeNull() else encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long? {
        return parseFlexibleLong(decoder)
    }
}

internal fun parseFlexibleLong(decoder: Decoder): Long? {
    if (decoder !is JsonDecoder) {
        return decoder.decodeLong()
    }
    val element = decoder.decodeJsonElement()
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    primitive.longOrNull?.let { return it }
    val trimmed = primitive.content.trim()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return null
    trimmed.toLongOrNull()?.let { return it }
    val asDouble = primitive.doubleOrNull ?: trimmed.toDoubleOrNull()
    return if (asDouble != null && asDouble.isFinite()) asDouble.toLong() else null
}
