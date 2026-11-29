package com.iptvmaster.app.core.common

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object Base64Utils {

    @OptIn(ExperimentalEncodingApi::class)
    fun decodeSafely(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val sanitized = input.trim().replace("\r", "").replace("\n", "")
        if (sanitized.isEmpty()) return ""
        if (sanitized.length % 4 == 1) return input

        val hasStandardChars = '+' in sanitized || '/' in sanitized
        val hasUrlSafeChars = '-' in sanitized || '_' in sanitized
        if (hasStandardChars && hasUrlSafeChars) return input

        val paddingIndex = sanitized.indexOf('=')
        if (paddingIndex != -1) {
            val paddingSuffix = sanitized.substring(paddingIndex)
            if (paddingSuffix.length > 2 || paddingSuffix.any { it != '=' }) return input
        }

        val isValidAlphabet = sanitized.all { ch ->
            ch in 'A'..'Z' ||
                ch in 'a'..'z' ||
                ch in '0'..'9' ||
                ch == '+' ||
                ch == '/' ||
                ch == '-' ||
                ch == '_' ||
                ch == '='
        }
        if (!isValidAlphabet) return input

        val padded = when (sanitized.length % 4) {
            2 -> if (paddingIndex == -1) "$sanitized==" else return input
            3 -> if (paddingIndex == -1) "$sanitized=" else return input
            else -> sanitized
        }

        val bytes = try {
            if (hasUrlSafeChars) {
                Base64.UrlSafe.decode(padded)
            } else {
                Base64.Default.decode(padded)
            }
        } catch (_: IllegalArgumentException) {
            return input
        }

        val decoded = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            return input
        }

        if (decoded.any { ch ->
                ch == '\uFFFD' ||
                    (ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') ||
                    ch.code == 0x7F
            }
        ) {
            return input
        }

        return decoded
    }

    fun decodeBase64OrRaw(input: String?): String = decodeSafely(input)
}
