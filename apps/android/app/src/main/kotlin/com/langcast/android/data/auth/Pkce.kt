package com.langcast.android.data.auth

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Authorization Code + PKCE, ported from apps/web/src/spotify.ts's
 * generateCodeVerifier/codeChallengeFromVerifier (crypto.getRandomValues +
 * crypto.subtle.digest there; SecureRandom + MessageDigest here).
 */
object Pkce {
    fun generateCodeVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return encode(bytes)
    }

    fun codeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return encode(digest)
    }

    // All three flags matter together — missing one produces a challenge
    // Spotify rejects with an opaque invalid_grant.
    private fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}
