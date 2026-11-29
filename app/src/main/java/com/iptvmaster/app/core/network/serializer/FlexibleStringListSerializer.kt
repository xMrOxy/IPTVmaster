package com.iptvmaster.app.core.network.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object FlexibleStringListSerializer : KSerializer<List<String>> {
    private val listSerializer = ListSerializer(String.serializer())

    override val descriptor: SerialDescriptor = listSerializer.descriptor

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeSerializableValue(listSerializer, value)
    }

    override fun deserialize(decoder: Decoder): List<String> {
        if (decoder !is JsonDecoder) {
            return decoder.decodeSerializableValue(listSerializer)
        }
        return when (val element = decoder.decodeJsonElement()) {
            is JsonNull -> emptyList()
            is JsonArray -> element.mapNotNull { item ->
                (item as? JsonPrimitive)?.takeIf { item !is JsonNull }?.content?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            is JsonPrimitive -> element.content.trim()
                .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                ?.let { listOf(it) } ?: emptyList()
            is JsonObject -> element.values.mapNotNull { item ->
                (item as? JsonPrimitive)?.takeIf { item !is JsonNull }?.content?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }
    }
}
