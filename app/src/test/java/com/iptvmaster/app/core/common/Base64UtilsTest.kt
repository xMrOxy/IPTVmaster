package com.iptvmaster.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class Base64UtilsTest {

    @Test
    fun decodeSafely_decodesStandardXtreamBase64() {
        assertEquals("La volta buona", Base64Utils.decodeSafely("TGEgdm9sdGEgYnVvbmE="))
        assertEquals("La volta buona", Base64Utils.decodeBase64OrRaw("TGEgdm9sdGEgYnVvbmE="))
    }

    @Test
    fun decodeSafely_decodesUtf8MultibyteBase64() {
        assertEquals("Città è ²", Base64Utils.decodeSafely("Q2l0dMOgIMOoIMKy"))
    }

    @Test
    fun decodeSafely_decodesUrlSafeBase64WithoutPadding() {
        // "Città è ²" URL-safe without '=' padding
        assertEquals("Città è ²", Base64Utils.decodeSafely("Q2l0dMOgIMOoIMKy"))
        // "film/2026?a=1" -> ZmlsbS8yMDI2P2E9MQ== -> URL-safe unpadded
        assertEquals("a+b/c", Base64Utils.decodeSafely("YStiL2M"))
    }

    @Test
    fun decodeSafely_preservesPlainTextFallback() {
        assertEquals("Rai 1 Live", Base64Utils.decodeSafely("Rai 1 Live"))
        assertEquals("News & Sports", Base64Utils.decodeSafely("News & Sports"))
        assertEquals("La volta buona", Base64Utils.decodeSafely("La volta buona"))
        assertEquals("Test", Base64Utils.decodeSafely("Test"))
    }

    @Test
    fun decodeSafely_returnsEmptyForNullOrBlank() {
        assertEquals("", Base64Utils.decodeSafely(null))
        assertEquals("", Base64Utils.decodeSafely(""))
        assertEquals("", Base64Utils.decodeSafely("   \n\t  "))
    }
}
