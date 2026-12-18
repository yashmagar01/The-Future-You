package com.yash.futureyou.data.remote

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Cryptographic nonce helpers for Android Credential Manager + Supabase ID-token sign-in.
 * Google receives the SHA-256 hex digest of [rawNonce]; Supabase receives [rawNonce] directly
 * and verifies that SHA-256(rawNonce) matches the nonce claim embedded in Google's ID token.
 */
object AuthNonce {
    private const val NONCE_BYTE_LENGTH = 32
    private val secureRandom = SecureRandom()

    fun generateRawNonce(byteLength: Int = NONCE_BYTE_LENGTH): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return bytes.toLowerHex()
    }

    fun sha256Hex(rawNonce: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawNonce.toByteArray(Charsets.UTF_8))
        return digest.toLowerHex()
    }

    private fun ByteArray.toLowerHex(): String = buildString(size * 2) {
        for (byte in this@toLowerHex) {
            val value = byte.toInt() and 0xFF
            append(HEX_CHARS[value ushr 4])
            append(HEX_CHARS[value and 0x0F])
        }
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()
}
