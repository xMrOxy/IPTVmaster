package com.iptvmaster.app.core.network.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

class SeasonsListSerializer<T>(
    private val elementSerializer: KSerializer<T>,
) : KSerializer<List<T>> {
    private val listSerializer = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = listSerializer.descriptor

    override fun serialize(encoder: Encoder, value: List<T>) {
        encoder.encodeSerializableValue(listSerializer, value)
    }

    override fun deserialize(decoder: Decoder): List<T> {
        if (decoder !is JsonDecoder) {
            return decoder.decodeSerializableValue(listSerializer)
        }
        return when (val element = decoder.decodeJsonElement()) {
            is JsonArray -> decoder.json.decodeFromJsonElement(listSerializer, element)
            is JsonObject -> element.values.map { child ->
                decoder.json.decodeFromJsonElement(elementSerializer, child)
            }
            is JsonNull -> emptyList()
            else -> emptyList()
        }
    }
}
