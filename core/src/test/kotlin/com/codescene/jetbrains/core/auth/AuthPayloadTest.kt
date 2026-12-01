package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.RpcJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthPayloadTest {
    @Test
    fun `inactive snapshot gives null for both builders`() {
        val snapshot = INACTIVE_SNAPSHOT

        assertNull(authPayload(snapshot))
        assertNull(authFlowPayload(snapshot))
    }

    @Test
    fun `active with null status gives null auth but present authFlow`() {
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = null,
            )

        assertNull(authPayload(snapshot))
        assertNotNull(authFlowPayload(snapshot))
    }

    @Test
    fun `required nulls survive in authPayload`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
                putNull("login")
                putNull("error")
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
                accounts = null,
                projects = null,
                repo = null,
                linkedProject = null,
            )

        val payload = authPayload(snapshot)

        assertNotNull(payload)
        assertTrue(payload!!.has("accounts"))
        assertTrue(payload.get("accounts").isNull)
        assertTrue(payload.has("projects"))
        assertTrue(payload.get("projects").isNull)
        assertTrue(payload.has("repo"))
        assertTrue(payload.get("repo").isNull)
        assertTrue(payload.has("linked-project"))
        assertTrue(payload.get("linked-project").isNull)
    }

    @Test
    fun `ace-credential is absent from webview status`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
                put("ace-credential", true)
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
            )

        val payload = authPayload(snapshot)

        assertNotNull(payload)
        val statusNode = payload!!.get("status")
        assertFalse("ace-credential should be removed", statusNode.has("ace-credential"))
        assertTrue("state should be present", statusNode.has("state"))
    }

    @Test
    fun `repo serialises as path and name`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }
        val repo = AuthRepoRef(path = "/workspace/repo", name = "repo")
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
                repo = repo,
            )

        val payload = authPayload(snapshot)

        assertNotNull(payload)
        val repoNode = payload!!.get("repo")
        assertNotNull(repoNode)
        assertFalse(repoNode.isNull)
        assertEquals("/workspace/repo", repoNode.get("path").asText())
        assertEquals("repo", repoNode.get("name").asText())
    }

    @Test
    fun `signInBannerHidden is present only when true in withAuth`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
                signInBannerHidden = true,
            )

        val payload = RpcJson.objectNode()
        val kotlinxPayload = jacksonToKotlinxJsonObject(payload)
        val injected = withAuth(kotlinxPayload, snapshot)

        assertTrue("signInBannerHidden should be present when true", injected.containsKey("signInBannerHidden"))
    }

    @Test
    fun `signInBannerHidden is absent when false in withAuth`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
                signInBannerHidden = false,
            )

        val payload = RpcJson.objectNode()
        val kotlinxPayload = jacksonToKotlinxJsonObject(payload)
        val injected = withAuth(kotlinxPayload, snapshot)

        assertFalse("signInBannerHidden should be absent when false", injected.containsKey("signInBannerHidden"))
    }

    @Test
    fun `ide-auth flag is appended once`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
            )

        val payload =
            kotlinx.serialization.json.buildJsonObject {
                put(
                    "featureFlags",
                    kotlinx.serialization.json.buildJsonArray {
                        add(kotlinx.serialization.json.JsonPrimitive("existing-flag"))
                    },
                )
            }

        val injected = withAuth(payload, snapshot)
        val flags = injected["featureFlags"] as kotlinx.serialization.json.JsonArray

        assertEquals(2, flags.size)
        assertTrue(flags.any { it is kotlinx.serialization.json.JsonPrimitive && it.content == "existing-flag" })
        assertTrue(flags.any { it is kotlinx.serialization.json.JsonPrimitive && it.content == IDE_AUTH_FLAG })
    }

    @Test
    fun `ide-auth flag is not duplicated`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
            )

        val payload =
            kotlinx.serialization.json.buildJsonObject {
                put(
                    "featureFlags",
                    kotlinx.serialization.json.buildJsonArray {
                        add(kotlinx.serialization.json.JsonPrimitive(IDE_AUTH_FLAG))
                    },
                )
            }

        val injected = withAuth(payload, snapshot)
        val flags = injected["featureFlags"] as kotlinx.serialization.json.JsonArray

        assertEquals(1, flags.size)
    }

    @Test
    fun `injectIntoMessage leaves non-update-renderer messages byte-identical`() {
        val message = """{"messageType":"other-message","payload":{}}"""
        val snapshot = INACTIVE_SNAPSHOT.copy(active = true)

        val result = injectIntoMessage(message, snapshot)

        assertEquals(message, result)
    }

    @Test
    fun `injectIntoMessage leaves inactive snapshots byte-identical`() {
        val message = """{"messageType":"update-renderer","payload":{}}"""
        val snapshot = INACTIVE_SNAPSHOT

        val result = injectIntoMessage(message, snapshot)

        assertEquals(message, result)
    }

    @Test
    fun `shouldShowAuthView is true only when active, surface is AUTH, and status is non-null`() {
        val status =
            RpcJson.objectNode().apply {
                put("state", "signed-in")
            }

        assertFalse(
            "inactive",
            shouldShowAuthView(INACTIVE_SNAPSHOT),
        )

        assertFalse(
            "active but surface is MONITOR",
            shouldShowAuthView(
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    surface = AuthSurface.MONITOR,
                ),
            ),
        )

        assertFalse(
            "active and AUTH surface but no status",
            shouldShowAuthView(
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = null,
                    surface = AuthSurface.AUTH,
                ),
            ),
        )

        assertTrue(
            "active, AUTH surface, and status present",
            shouldShowAuthView(
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    surface = AuthSurface.AUTH,
                ),
            ),
        )
    }

    private fun jacksonToKotlinxJsonObject(
        node: com.fasterxml.jackson.databind.JsonNode,
    ): kotlinx.serialization.json.JsonObject {
        val map = mutableMapOf<String, kotlinx.serialization.json.JsonElement>()
        node.fields().forEachRemaining { (key, value) ->
            map[key] = jacksonToKotlinxElement(value)
        }
        return kotlinx.serialization.json.JsonObject(map)
    }

    private fun jacksonToKotlinxElement(
        node: com.fasterxml.jackson.databind.JsonNode,
    ): kotlinx.serialization.json.JsonElement =
        when {
            node.isNull -> kotlinx.serialization.json.JsonNull
            node.isBoolean -> kotlinx.serialization.json.JsonPrimitive(node.asBoolean())
            node.isTextual -> kotlinx.serialization.json.JsonPrimitive(node.asText())
            node.isInt -> kotlinx.serialization.json.JsonPrimitive(node.asInt())
            node.isLong -> kotlinx.serialization.json.JsonPrimitive(node.asLong())
            node.isDouble -> kotlinx.serialization.json.JsonPrimitive(node.asDouble())
            node.isArray -> {
                val elements = mutableListOf<kotlinx.serialization.json.JsonElement>()
                node.forEach { elements.add(jacksonToKotlinxElement(it)) }
                kotlinx.serialization.json.JsonArray(elements)
            }
            node.isObject -> {
                val map = mutableMapOf<String, kotlinx.serialization.json.JsonElement>()
                node.fields().forEachRemaining { (key, value) ->
                    map[key] = jacksonToKotlinxElement(value)
                }
                kotlinx.serialization.json.JsonObject(map)
            }
            else -> kotlinx.serialization.json.JsonNull
        }
}
