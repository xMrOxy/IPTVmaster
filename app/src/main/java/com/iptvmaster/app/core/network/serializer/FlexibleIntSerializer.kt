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
import kotlinx.serialization.json.intOrNull

object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int {
        return parseFlexibleInt(decoder) ?: 0
    }
}

object FlexibleNullableIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleNullableInt", PrimitiveKind.INT).nullable

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int? {
        return parseFlexibleInt(decoder)
    }
}

internal fun parseFlexibleInt(decoder: Decoder): Int? {
    if (decoder !is JsonDecoder) {
        return decoder.decodeInt()
    }
    val element = decoder.decodeJsonElement()
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    primitive.intOrNull?.let { return it }
    val trimmed = primitive.content.trim()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return null
    trimmed.toIntOrNull()?.let { return it }
    val asDouble = primitive.doubleOrNull ?: trimmed.toDoubleOrNull()
    return if (asDouble != null && asDouble.isFinite()) asDouble.toInt() else null
}
