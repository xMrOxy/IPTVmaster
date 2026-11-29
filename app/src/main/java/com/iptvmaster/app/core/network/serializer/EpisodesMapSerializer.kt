package com.iptvmaster.app.core.network.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

class EpisodesMapSerializer<K, V>(
    private val keySerializer: KSerializer<K>,
    private val valueSerializer: KSerializer<V>,
) : KSerializer<Map<K, V>> {
    private val mapSerializer = MapSerializer(keySerializer, valueSerializer)

    override val descriptor: SerialDescriptor = mapSerializer.descriptor

    override fun serialize(encoder: Encoder, value: Map<K, V>) {
        encoder.encodeSerializableValue(mapSerializer, value)
    }

    override fun deserialize(decoder: Decoder): Map<K, V> {
        if (decoder !is JsonDecoder) {
            return decoder.decodeSerializableValue(mapSerializer)
        }
        val element = decoder.decodeJsonElement()
        return when (element) {
            is JsonObject -> decoder.json.decodeFromJsonElement(mapSerializer, element)
            is JsonArray, is JsonNull -> emptyMap()
            else -> emptyMap()
        }
    }
}
