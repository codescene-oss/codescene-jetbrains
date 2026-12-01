package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.auth.accountDataKey
import com.codescene.jetbrains.core.auth.webviewStatus
import com.codescene.jetbrains.core.cli.AuthNotices
import com.fasterxml.jackson.databind.JsonNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractAuthInboundTest {
    private val bundle = ContractBundle.default
    private val jackson = ContractBundle.mapper

    private fun variants(entity: String): List<String> = bundle.fixtureKind(entity).variants

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    @Test
    fun `every auth-status fixture passes AuthNotices status unchanged and validates as AuthStatus`() {
        variants("auth-status").forEach { variant ->
            val original = fixture("auth-status", variant)

            val passed = AuthNotices.status("cs-ide/authStatusChanged", original)

            assertEquals("Failed for auth-status/$variant", original, passed)
            bundle.assertValid("auth.json", "AuthStatus", passed!!)
        }
    }

    @Test
    fun `AuthNotices status returns null for non-matching methods`() {
        val params = fixture("auth-status", "signed-in")

        assertNull(AuthNotices.status("other-method", params))
        assertNull(AuthNotices.status("cs-ide/auth-status", params))
    }

    @Test
    fun `webviewStatus removes only ace-credential and keeps every required null`() {
        val signedIn = fixture("auth-status", "signed-in")
        val signingIn = fixture("auth-status", "signing-in")

        val signedInWebview = webviewStatus(signedIn)
        val signingInWebview = webviewStatus(signingIn)

        assertFalse("ace-credential should be removed", signedInWebview.has("ace-credential"))
        assertTrue("state should be present", signedInWebview.has("state"))
        assertTrue("server should be present", signedInWebview.has("server"))

        assertNotNull(signingInWebview.get("user"))
        assertTrue(signingInWebview.get("user").isNull)
        assertNotNull(signingInWebview.get("account"))
        assertTrue(signingInWebview.get("account").isNull)
        assertNotNull(signingInWebview.get("license"))
        assertTrue(signingInWebview.get("license").isNull)
        assertNotNull(signingInWebview.get("login"))
        assertFalse(signingInWebview.get("login").isNull)
        assertNotNull(signingInWebview.get("error"))
        assertTrue(signingInWebview.get("error").isNull)
    }

    @Test
    fun `webviewStatus on null returns empty object`() {
        val result = webviewStatus(null)

        assertTrue(result.isEmpty)
    }

    @Test
    fun `accountDataKey is non-null exactly for signed-in fixtures with account`() {
        val signedInWithAccountVariants =
            listOf(
                "signed-in",
                "signed-in-reauthorize-needed",
                "signed-in-with-error",
            )
        val withoutAccountDataKeyVariants =
            variants("auth-status").filterNot { it in signedInWithAccountVariants }

        signedInWithAccountVariants.forEach { variant ->
            val status = fixture("auth-status", variant)
            assertNotNull("Should have key for $variant", accountDataKey(status))
        }

        withoutAccountDataKeyVariants.forEach { variant ->
            val status = fixture("auth-status", variant)
            assertNull("Should not have key for $variant", accountDataKey(status))
        }
    }

    @Test
    fun `account-list fixtures validate`() {
        variants("account-list").forEach { variant ->
            val accounts = fixture("account-list", variant)
            bundle.assertValid("auth.json", "AccountList", accounts)
        }
    }

    @Test
    fun `project-list fixtures validate`() {
        variants("project-list").forEach { variant ->
            val projects = fixture("project-list", variant)
            bundle.assertValid("auth.json", "ProjectList", projects)
        }
    }

    @Test
    fun `project-link fixtures validate`() {
        variants("project-link").forEach { variant ->
            val link = fixture("project-link", variant)
            bundle.assertValid("auth.json", "ProjectLink", link)
        }
    }
}
