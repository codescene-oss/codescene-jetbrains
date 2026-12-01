package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractAuthOutboundTest {
    private val bundle = ContractBundle.default
    private val jackson = ContractBundle.mapper
    private var capturedMethod: String? = null
    private var capturedParams: JsonNode? = null

    private val client =
        AuthClient(
            transport =
                CsIdeTransport { method, params ->
                    capturedMethod = method
                    capturedParams = params
                    CompletableFuture.completedFuture(jackson.createObjectNode())
                },
        )

    private fun assertKebabKeys(node: JsonNode) = ContractBundle.assertKebabKeys(node)

    private val methodSchemas =
        mapOf(
            "cs-ide/auth-configure" to ("auth.json" to "AuthConfigureParams"),
            "cs-ide/auth-status" to ("auth.json" to "EmptyParams"),
            "cs-ide/auth-login" to ("auth.json" to "EmptyParams"),
            "cs-ide/auth-reauthorize" to ("auth.json" to "EmptyParams"),
            "cs-ide/auth-cancel-login" to ("auth.json" to "CancelLoginParams"),
            "cs-ide/auth-logout" to ("auth.json" to "EmptyParams"),
            "cs-ide/auth-list-accounts" to ("auth.json" to "EmptyParams"),
            "cs-ide/auth-select-account" to ("auth.json" to "SelectAccountParams"),
            "cs-ide/auth-sync-account" to ("auth.json" to "RepoPathParams"),
            "cs-ide/projects-list" to ("auth.json" to "EmptyParams"),
            "cs-ide/project-link-get" to ("auth.json" to "RepoPathParams"),
            "cs-ide/project-link-set" to ("auth.json" to "ProjectLinkSetParams"),
        )

    private fun assertValidParams(
        method: String,
        params: JsonNode,
    ) {
        val (schemaFile, definition) = methodSchemas[method] ?: throw AssertionError("Method $method not known")
        bundle.assertValid(schemaFile, definition, params)
    }

    @Test
    fun `configure with null values writes both keys as explicit null and validates`() {
        client.configure(null, null)

        assertEquals("cs-ide/auth-configure", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-configure", capturedParams!!)
        val nullValuesFixture = bundle.fixture("auth-configure-params", "null-values")
        assertEquals(nullValuesFixture, capturedParams)
    }

    @Test
    fun `configure with values writes both keys and validates`() {
        client.configure("https://server.example.invalid", "fake-token")

        assertEquals("cs-ide/auth-configure", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-configure", capturedParams!!)
        assertEquals("https://server.example.invalid", capturedParams!!.get("server-url").asText())
        assertEquals("fake-token", capturedParams!!.get("access-token").asText())
        assertEquals(2, capturedParams!!.size())
    }

    @Test
    fun `status writes empty params and validates`() {
        client.status()

        assertEquals("cs-ide/auth-status", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-status", capturedParams!!)
    }

    @Test
    fun `login writes empty params and validates`() {
        client.login()

        assertEquals("cs-ide/auth-login", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-login", capturedParams!!)
    }

    @Test
    fun `reauthorize writes empty params and validates`() {
        client.reauthorize()

        assertEquals("cs-ide/auth-reauthorize", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-reauthorize", capturedParams!!)
    }

    @Test
    fun `logout writes empty params and validates`() {
        client.logout()

        assertEquals("cs-ide/auth-logout", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-logout", capturedParams!!)
    }

    @Test
    fun `listAccounts writes empty params and validates`() {
        client.listAccounts()

        assertEquals("cs-ide/auth-list-accounts", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-list-accounts", capturedParams!!)
    }

    @Test
    fun `listProjects writes empty params and validates`() {
        client.listProjects()

        assertEquals("cs-ide/projects-list", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/projects-list", capturedParams!!)
    }

    @Test
    fun `cancelLogin writes login-id and validates`() {
        client.cancelLogin("fake-login-id")

        assertEquals("cs-ide/auth-cancel-login", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-cancel-login", capturedParams!!)
        assertEquals("fake-login-id", capturedParams!!.get("login-id").asText())
    }

    @Test
    fun `selectAccount writes account-id and validates`() {
        client.selectAccount("account-123")

        assertEquals("cs-ide/auth-select-account", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-select-account", capturedParams!!)
        assertEquals("account-123", capturedParams!!.get("account-id").asText())
    }

    @Test
    fun `syncAccount writes repo-path and validates`() {
        client.syncAccount("/path/to/repo")

        assertEquals("cs-ide/auth-sync-account", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/auth-sync-account", capturedParams!!)
        assertEquals("/path/to/repo", capturedParams!!.get("repo-path").asText())
    }

    @Test
    fun `getProjectLink writes repo-path and validates`() {
        client.getProjectLink("/path/to/repo")

        assertEquals("cs-ide/project-link-get", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/project-link-get", capturedParams!!)
        assertEquals("/path/to/repo", capturedParams!!.get("repo-path").asText())
    }

    @Test
    fun `setProjectLink with null projectId writes explicit null and validates`() {
        client.setProjectLink("/path/to/repo", null)

        assertEquals("cs-ide/project-link-set", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/project-link-set", capturedParams!!)
        assertEquals("/path/to/repo", capturedParams!!.get("repo-path").asText())
        assertTrue(capturedParams!!.has("project-id"))
        assertTrue(capturedParams!!.get("project-id").isNull)
    }

    @Test
    fun `setProjectLink with projectId writes both keys and validates`() {
        client.setProjectLink("/path/to/repo", "project-7")

        assertEquals("cs-ide/project-link-set", capturedMethod)
        assertKebabKeys(capturedParams!!)
        assertValidParams("cs-ide/project-link-set", capturedParams!!)
        assertEquals("/path/to/repo", capturedParams!!.get("repo-path").asText())
        assertEquals("project-7", capturedParams!!.get("project-id").asText())
    }

    @Test
    fun `all AuthClient methods match the declared auth methods`() {
        val clientMethods = methodSchemas.keys
        val expectedMethods =
            setOf(
                "cs-ide/auth-configure",
                "cs-ide/auth-status",
                "cs-ide/auth-login",
                "cs-ide/auth-reauthorize",
                "cs-ide/auth-cancel-login",
                "cs-ide/auth-logout",
                "cs-ide/auth-list-accounts",
                "cs-ide/auth-select-account",
                "cs-ide/auth-sync-account",
                "cs-ide/projects-list",
                "cs-ide/project-link-get",
                "cs-ide/project-link-set",
            )
        assertEquals(expectedMethods, clientMethods)
    }
}
