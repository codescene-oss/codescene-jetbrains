package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthJsonTest {
    private val bundle = ContractBundle.default
    private val jackson = ContractBundle.mapper

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    private fun json(text: String): JsonNode = jackson.readTree(text)

    @Test
    fun `state accessor on fixtures`() {
        assertEquals("signed-in", state(fixture("auth-status", "signed-in")))
        assertEquals("signing-in", state(fixture("auth-status", "signing-in")))
        assertEquals("signed-out", state(fixture("auth-status", "signed-out")))
    }

    @Test
    fun `state on null and missing field`() {
        assertNull(state(null))
        assertNull(state(json("{}")))
    }

    @Test
    fun `credentialSource accessor on fixtures`() {
        assertEquals("oauth", credentialSource(fixture("auth-status", "signed-in")))
        assertEquals("setting-token", credentialSource(fixture("auth-status", "signed-in-setting-token-onprem")))
        assertEquals("env-token", credentialSource(fixture("auth-status", "env-token-override")))
    }

    @Test
    fun `credentialSource on null fixture value`() {
        assertNull(credentialSource(fixture("auth-status", "signing-in")))
    }

    @Test
    fun `credentialSource on null and missing field`() {
        assertNull(credentialSource(null))
        assertNull(credentialSource(json("{}")))
    }

    @Test
    fun `isSignedIn accessor on fixtures`() {
        assertTrue(isSignedIn(fixture("auth-status", "signed-in")))
        assertFalse(isSignedIn(fixture("auth-status", "signing-in")))
        assertFalse(isSignedIn(fixture("auth-status", "signed-out")))
    }

    @Test
    fun `isSignedIn on null and missing field`() {
        assertFalse(isSignedIn(null))
        assertFalse(isSignedIn(json("{}")))
    }

    @Test
    fun `envTokenPresent accessor on fixtures`() {
        assertTrue(envTokenPresent(fixture("auth-status", "env-token-override")))
        assertFalse(envTokenPresent(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `envTokenPresent on null and missing field`() {
        assertFalse(envTokenPresent(null))
        assertFalse(envTokenPresent(json("{}")))
    }

    @Test
    fun `oauthSupported accessor on fixtures`() {
        assertEquals(true, oauthSupported(fixture("auth-status", "signed-in")))
        assertEquals(false, oauthSupported(fixture("auth-status", "signed-out-oauth-unsupported")))
    }

    @Test
    fun `oauthSupported on null fixture value`() {
        val withNullValue = json("""{"oauth-supported": null}""")
        assertNull(oauthSupported(withNullValue))
    }

    @Test
    fun `oauthSupported on null and missing field`() {
        assertNull(oauthSupported(null))
        assertNull(oauthSupported(json("{}")))
    }

    @Test
    fun `reauthorizeNeeded accessor on fixtures`() {
        assertTrue(reauthorizeNeeded(fixture("auth-status", "signed-in-reauthorize-needed")))
        assertFalse(reauthorizeNeeded(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `reauthorizeNeeded on null and missing field`() {
        assertFalse(reauthorizeNeeded(null))
        assertFalse(reauthorizeNeeded(json("{}")))
    }

    @Test
    fun `userId accessor on fixtures`() {
        assertEquals("1234", userId(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `userId on null fixture value`() {
        assertNull(userId(fixture("auth-status", "signing-in")))
    }

    @Test
    fun `userId on null and missing field`() {
        assertNull(userId(null))
        assertNull(userId(json("{}")))
        assertNull(userId(json("""{"user": null}""")))
    }

    @Test
    fun `loginId accessor on fixtures`() {
        assertEquals("fake-login-id", loginId(fixture("auth-status", "signing-in")))
    }

    @Test
    fun `loginId on null fixture value`() {
        assertNull(loginId(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `loginId on null and missing field`() {
        assertNull(loginId(null))
        assertNull(loginId(json("{}")))
        assertNull(loginId(json("""{"login": null}""")))
    }

    @Test
    fun `authorizeUrl accessor on fixtures`() {
        val url = authorizeUrl(fixture("auth-status", "signing-in"))
        assertTrue(url!!.startsWith("https://"))
        assertTrue(url.contains("oauth2/auth"))
    }

    @Test
    fun `authorizeUrl on null fixture value`() {
        assertNull(authorizeUrl(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `authorizeUrl on null and missing field`() {
        assertNull(authorizeUrl(null))
        assertNull(authorizeUrl(json("{}")))
        assertNull(authorizeUrl(json("""{"login": null}""")))
    }

    @Test
    fun `patUrl accessor on fixtures`() {
        val url = patUrl(fixture("auth-status", "signed-in"))
        assertEquals("https://cloud.example.invalid/users/me/pat", url)
    }

    @Test
    fun `patUrl on null and missing field`() {
        assertNull(patUrl(null))
        assertNull(patUrl(json("{}")))
        assertNull(patUrl(json("""{"server": {}}""")))
    }

    @Test
    fun `errorCode accessor on fixtures`() {
        assertEquals("auth/session-revoked", errorCode(fixture("auth-status", "signed-out-with-error")))
    }

    @Test
    fun `errorCode on null fixture value`() {
        assertNull(errorCode(fixture("auth-status", "signed-in")))
    }

    @Test
    fun `errorCode on null and missing field`() {
        assertNull(errorCode(null))
        assertNull(errorCode(json("{}")))
        assertNull(errorCode(json("""{"error": null}""")))
    }

    @Test
    fun `accountDataKey for signed-in fixture`() {
        val key = accountDataKey(fixture("auth-status", "signed-in"))
        assertEquals("https://cloud.example.invalid|oauth|1234|42", key)
    }

    @Test
    fun `accountDataKey for a signed-in status without an account keeps empty parts`() {
        val key = accountDataKey(fixture("auth-status", "signed-in-setting-token-onprem"))
        assertEquals("https://onprem.example.invalid|setting-token|17|", key)
    }

    @Test
    fun `accountDataKey for not signed-in fixture`() {
        assertNull(accountDataKey(fixture("auth-status", "signed-out")))
        assertNull(accountDataKey(fixture("auth-status", "signing-in")))
    }

    @Test
    fun `accountDataKey on null and missing fields`() {
        assertNull(accountDataKey(null))
        assertNull(accountDataKey(json("{}")))
    }

    @Test
    fun `webviewStatus removes ace-credential`() {
        val original = fixture("auth-status", "signed-in")
        val webview = webviewStatus(original)

        assertFalse(webview.has("ace-credential"))
        assertTrue(webview.has("state"))
        assertTrue(webview.has("server"))
    }

    @Test
    fun `webviewStatus on null returns empty object`() {
        val result = webviewStatus(null)
        assertTrue(result.isEmpty)
    }

    @Test
    fun `isOpenableUrl accepts http and https`() {
        assertTrue(isOpenableUrl("http://example.com"))
        assertTrue(isOpenableUrl("https://example.com"))
        assertTrue(isOpenableUrl("https://codescene.io/users/me/pat"))
    }

    @Test
    fun `isOpenableUrl rejects javascript and file URLs`() {
        assertFalse(isOpenableUrl("javascript:alert(1)"))
        assertFalse(isOpenableUrl("file:///etc/passwd"))
        assertFalse(isOpenableUrl("data:text/html,<script>alert(1)</script>"))
    }

    @Test
    fun `isOpenableUrl rejects relative and blank URLs`() {
        assertFalse(isOpenableUrl("/relative/path"))
        assertFalse(isOpenableUrl("relative"))
        assertFalse(isOpenableUrl(""))
        assertFalse(isOpenableUrl(null))
        assertFalse(isOpenableUrl("   "))
    }

    @Test
    fun `isOpenableUrl rejects URLs without host`() {
        assertFalse(isOpenableUrl("http://"))
        assertFalse(isOpenableUrl("https://"))
    }
}
