package com.iptvmaster.app.core.network.serializer

import com.iptvmaster.app.core.network.NetworkClientFactory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefensiveSerializersTest {

    private val json = NetworkClientFactory.createJson()

    @Serializable
    private data class LongHolder(
        @Serializable(with = FlexibleLongSerializer::class)
        val requiredId: Long = 0L,
        @Serializable(with = FlexibleNullableLongSerializer::class)
        val optionalId: Long? = null,
    )

    @Serializable
    private data class IntHolder(
        @Serializable(with = FlexibleIntSerializer::class)
        val requiredNum: Int = 0,
        @Serializable(with = FlexibleNullableIntSerializer::class)
        val optionalNum: Int? = null,
    )

    @Serializable
    private data class DoubleHolder(
        @Serializable(with = FlexibleDoubleSerializer::class)
        val rating: Double? = null,
    )

    @Serializable
    private data class BooleanHolder(
        @Serializable(with = FlexibleBooleanSerializer::class)
        val enabled: Boolean = false,
    )

    @Serializable
    private data class MovieDetail(
        val name: String = "",
    )

    private object MovieDetailSerializer :
        EmptyArrayAsNullObjectSerializer<MovieDetail>(MovieDetail.serializer())

    @Serializable
    private data class VodResponse(
        @Serializable(with = MovieDetailSerializer::class)
        val info: MovieDetail? = null,
    )

    @Serializable
    private data class EpisodeStub(
        val id: Long = 0L,
    )

    @Serializable
    private data class SeriesResponse(
        @Serializable(with = EpisodesMapSerializer::class)
        val episodes: Map<String, List<EpisodeStub>> = emptyMap(),
    )

    @Serializable
    private data class SeasonStub(
        @SerialName("season_number")
        val seasonNumber: Int = 0,
    )

    @Serializable
    private data class SeasonsResponse(
        @Serializable(with = SeasonsListSerializer::class)
        val seasons: List<SeasonStub> = emptyList(),
    )

    @Serializable
    private data class BackdropHolder(
        @Serializable(with = FlexibleStringListSerializer::class)
        @SerialName("backdrop_path")
        val backdropPath: List<String> = emptyList(),
    )

    @Serializable
    private data class LenientDto(
        val name: String = "default",
        val count: Int = 42,
    )

    @Test
    fun flexibleLongSerializer_handlesNumbersStringsAndInvalidInputs() {
        assertEquals(123L, json.decodeFromString<LongHolder>("""{"requiredId":123}""").requiredId)
        assertEquals(
            2144287060L,
            json.decodeFromString<LongHolder>("""{"requiredId":2144287060}""").requiredId,
        )
        assertEquals(
            3000000000L,
            json.decodeFromString<LongHolder>("""{"requiredId":3000000000}""").requiredId,
        )
        assertEquals(
            2144287060L,
            json.decodeFromString<LongHolder>("""{"requiredId":"2144287060"}""").requiredId,
        )
        assertEquals(42L, json.decodeFromString<LongHolder>("""{"requiredId":"42.0"}""").requiredId)
        assertEquals(0L, json.decodeFromString<LongHolder>("""{"requiredId":""}""").requiredId)
        assertEquals(0L, json.decodeFromString<LongHolder>("""{"requiredId":"N/A"}""").requiredId)
        assertEquals(0L, json.decodeFromString<LongHolder>("""{"requiredId":null}""").requiredId)

        assertEquals(
            3000000000L,
            json.decodeFromString<LongHolder>("""{"optionalId":"3000000000"}""").optionalId,
        )
        assertNull(json.decodeFromString<LongHolder>("""{"optionalId":""}""").optionalId)
        assertNull(json.decodeFromString<LongHolder>("""{"optionalId":"N/A"}""").optionalId)
        assertNull(json.decodeFromString<LongHolder>("""{"optionalId":null}""").optionalId)
    }

    @Test
    fun flexibleIntSerializer_handlesNumbersStringsAndInvalidInputs() {
        assertEquals(14, json.decodeFromString<IntHolder>("""{"requiredNum":14}""").requiredNum)
        assertEquals(14, json.decodeFromString<IntHolder>("""{"requiredNum":"14"}""").requiredNum)
        assertEquals(14, json.decodeFromString<IntHolder>("""{"requiredNum":"14.0"}""").requiredNum)
        assertEquals(0, json.decodeFromString<IntHolder>("""{"requiredNum":""}""").requiredNum)
        assertEquals(0, json.decodeFromString<IntHolder>("""{"requiredNum":"abc"}""").requiredNum)
        assertEquals(0, json.decodeFromString<IntHolder>("""{"requiredNum":null}""").requiredNum)

        assertEquals(14, json.decodeFromString<IntHolder>("""{"optionalNum":"14"}""").optionalNum)
        assertNull(json.decodeFromString<IntHolder>("""{"optionalNum":""}""").optionalNum)
        assertNull(json.decodeFromString<IntHolder>("""{"optionalNum":"abc"}""").optionalNum)
        assertNull(json.decodeFromString<IntHolder>("""{"optionalNum":null}""").optionalNum)
    }

    @Test
    fun flexibleDoubleSerializer_handlesCommaDecimalAndEmptyValues() {
        assertEquals(4.25, json.decodeFromString<DoubleHolder>("""{"rating":4.25}""").rating!!, 0.001)
        assertEquals(4.0, json.decodeFromString<DoubleHolder>("""{"rating":4}""").rating!!, 0.001)
        assertEquals(8.5, json.decodeFromString<DoubleHolder>("""{"rating":"8.5"}""").rating!!, 0.001)
        assertEquals(8.5, json.decodeFromString<DoubleHolder>("""{"rating":"8,5"}""").rating!!, 0.001)
        assertNull(json.decodeFromString<DoubleHolder>("""{"rating":""}""").rating)
        assertNull(json.decodeFromString<DoubleHolder>("""{"rating":"N/A"}""").rating)
        assertNull(json.decodeFromString<DoubleHolder>("""{"rating":"null"}""").rating)
        assertNull(json.decodeFromString<DoubleHolder>("""{"rating":null}""").rating)
    }

    @Test
    fun flexibleBooleanSerializer_handlesNumericAndStringBooleans() {
        assertEquals(true, json.decodeFromString<BooleanHolder>("""{"enabled":true}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":false}""").enabled)
        assertEquals(true, json.decodeFromString<BooleanHolder>("""{"enabled":1}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":0}""").enabled)
        assertEquals(true, json.decodeFromString<BooleanHolder>("""{"enabled":"1"}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":"0"}""").enabled)
        assertEquals(true, json.decodeFromString<BooleanHolder>("""{"enabled":"true"}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":"false"}""").enabled)
        assertEquals(true, json.decodeFromString<BooleanHolder>("""{"enabled":"yes"}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":""}""").enabled)
        assertEquals(false, json.decodeFromString<BooleanHolder>("""{"enabled":null}""").enabled)
    }

    @Test
    fun emptyArrayAsNullObjectSerializer_handlesObjectEmptyArrayNullAndBlankString() {
        assertEquals(
            MovieDetail(name = "Movie"),
            json.decodeFromString<VodResponse>("""{"info":{"name":"Movie"}}""").info,
        )
        assertNull(json.decodeFromString<VodResponse>("""{"info":[]}""").info)
        assertNull(json.decodeFromString<VodResponse>("""{"info":null}""").info)
        assertNull(json.decodeFromString<VodResponse>("""{"info":""}""").info)
    }

    @Test
    fun episodesMapSerializer_handlesObjectEmptyArrayAndNull() {
        val parsed = json.decodeFromString<SeriesResponse>("""{"episodes":{"1":[{"id":10}]}}""")
        assertEquals(listOf(EpisodeStub(id = 10L)), parsed.episodes["1"])

        assertEquals(
            emptyMap<String, List<EpisodeStub>>(),
            json.decodeFromString<SeriesResponse>("""{"episodes":[]}""").episodes,
        )
        assertEquals(
            emptyMap<String, List<EpisodeStub>>(),
            json.decodeFromString<SeriesResponse>("""{"episodes":null}""").episodes,
        )
    }

    @Test
    fun seasonsListSerializer_handlesArrayPhpMapEmptyArrayAndNull() {
        assertEquals(
            listOf(SeasonStub(seasonNumber = 1)),
            json.decodeFromString<SeasonsResponse>("""{"seasons":[{"season_number":1}]}""").seasons,
        )
        assertEquals(
            listOf(SeasonStub(seasonNumber = 1)),
            json.decodeFromString<SeasonsResponse>("""{"seasons":{"1":{"season_number":1}}}""").seasons,
        )
        assertEquals(
            emptyList<SeasonStub>(),
            json.decodeFromString<SeasonsResponse>("""{"seasons":[]}""").seasons,
        )
        assertEquals(
            emptyList<SeasonStub>(),
            json.decodeFromString<SeasonsResponse>("""{"seasons":null}""").seasons,
        )
    }

    @Test
    fun flexibleStringListSerializer_handlesArraySingleStringBlankAndNull() {
        assertEquals(
            listOf("a", "b"),
            json.decodeFromString<BackdropHolder>("""{"backdrop_path":["a","","b"]}""").backdropPath,
        )
        assertEquals(
            listOf("https://example.com/1.jpg"),
            json.decodeFromString<BackdropHolder>("""{"backdrop_path":"https://example.com/1.jpg"}""").backdropPath,
        )
        assertEquals(
            emptyList<String>(),
            json.decodeFromString<BackdropHolder>("""{"backdrop_path":""}""").backdropPath,
        )
        assertEquals(
            emptyList<String>(),
            json.decodeFromString<BackdropHolder>("""{"backdrop_path":null}""").backdropPath,
        )
    }

    @Test
    fun networkClientFactoryJson_ignoresUnknownKeysAndUsesDefaults() {
        val parsed = json.decodeFromString<LenientDto>("""{name:"Film",unknown_field:999,count:null}""")
        assertEquals("Film", parsed.name)
        assertEquals(42, parsed.count)
    }
}
