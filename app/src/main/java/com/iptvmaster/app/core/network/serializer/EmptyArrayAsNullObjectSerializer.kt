package com.iptvmaster.app.core.network.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

open class EmptyArrayAsNullObjectSerializer<T : Any>(
    private val dataSerializer: KSerializer<T>,
) : KSerializer<T?> {
    private val nullableSerializer = dataSerializer.nullable

    override val descriptor: SerialDescriptor = nullableSerializer.descriptor

    override fun serialize(encoder: Encoder, value: T?) {
        encoder.encodeSerializableValue(nullableSerializer, value)
    }

    override fun deserialize(decoder: Decoder): T? {
        if (decoder !is JsonDecoder) {
            return decoder.decodeSerializableValue(nullableSerializer)
        }
        val element = decoder.decodeJsonElement()
        return when {
            element is JsonNull -> null
            element is JsonArray && element.isEmpty() -> null
            element is JsonPrimitive && element.isString && element.content.isBlank() -> null
            element is JsonObject -> decoder.json.decodeFromJsonElement(dataSerializer, element)
            else -> null
        }
    }
}
