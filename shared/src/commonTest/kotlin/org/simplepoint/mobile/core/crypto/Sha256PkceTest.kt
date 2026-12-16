package org.simplepoint.mobile.core.crypto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class Sha256PkceTest {

    @Test
    fun sha256MatchesNistStandardVectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256Pkce.sha256("".encodeToByteArray()).toHex()
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256Pkce.sha256("abc".encodeToByteArray()).toHex()
        )
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Sha256Pkce.sha256("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()).toHex()
        )
    }

    @Test
    fun pkceS256MatchesRfc7636AppendixBExactVector() {
        // RFC 7636 Appendix B official test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, Sha256Pkce.computeS256Challenge(verifier))
    }

    @Test
    fun generatedPkceChallengeIsUrlSafeAndHighEntropy() {
        val first = Sha256Pkce.createChallenge()
        val second = Sha256Pkce.createChallenge()
        assertTrue(first.verifier.length in 43..128)
        assertTrue(first.challenge.length == 43)
        assertNotEquals(first.verifier, second.verifier)
        val allowed = Regex("^[A-Za-z0-9_-]+$")
        assertTrue(allowed.matches(first.verifier))
        assertTrue(allowed.matches(first.challenge))
    }

    private fun ByteArray.toHex(): String = joinToString("") { byte ->
        val v = byte.toInt() and 0xFF
        val hi = "0123456789abcdef"[v ushr 4]
        val lo = "0123456789abcdef"[v and 0x0F]
        "$hi$lo"
    }
}
