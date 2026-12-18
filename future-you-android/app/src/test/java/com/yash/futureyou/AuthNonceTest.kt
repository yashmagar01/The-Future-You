package com.yash.futureyou

import com.yash.futureyou.data.remote.AuthNonce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthNonceTest {

    @Test
    fun generatesUniqueLowercaseHexRawNonce() {
        val first = AuthNonce.generateRawNonce()
        val second = AuthNonce.generateRawNonce()
        assertEquals(64, first.length)
        assertTrue(first.matches(Regex("[0-9a-f]{64}")))
        assertNotEquals(first, second)
    }

    @Test
    fun hashesKnownInputToExactSha256HexDigest() {
        val digest = AuthNonce.sha256Hex("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest)
    }
}
