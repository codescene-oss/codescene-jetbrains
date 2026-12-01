package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.RpcJson
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostMessageScriptTest {
    private val homeMessage = """{"messageType":"update-renderer","payload":{"view":"home"}}"""
    private val activeSnapshot =
        INACTIVE_SNAPSHOT.copy(active = true, status = RpcJson.mapper.readTree("""{"state":"signed-in"}"""))

    private fun script(message: String) = "window.postMessage(JSON.parse(${Json.encodeToString(message)}));"

    @Test
    fun `an inactive snapshot posts the message unchanged`() {
        assertEquals(script(homeMessage), postMessageScript(homeMessage, INACTIVE_SNAPSHOT))
    }

    @Test
    fun `an active snapshot posts the message with auth injected`() {
        val injected = injectIntoMessage(homeMessage, activeSnapshot)

        val result = postMessageScript(homeMessage, activeSnapshot)

        assertTrue(injected.contains("\"auth\""))
        assertEquals(script(injected), result)
    }

    @Test
    fun `the message is embedded as an escaped JavaScript string literal`() {
        val message = """{"messageType":"other","payload":"quote \" and </script>"}"""

        val result = postMessageScript(message, INACTIVE_SNAPSHOT)

        val literal = result.removePrefix("window.postMessage(JSON.parse(").removeSuffix("));")
        assertEquals(message, Json.decodeFromString<String>(literal))
    }

    @Test
    fun `numbers outside the long range are posted as null in an injected payload`() {
        val bigNumber = "123456789012345678901234567890"
        val message = """{"messageType":"update-renderer","payload":{"view":"home","big":$bigNumber}}"""

        val injected = RpcJson.mapper.readTree(injectIntoMessage(message, activeSnapshot))

        assertTrue(injected.get("payload").get("big").isNull)
        assertEquals("home", injected.get("payload").get("view").asText())
    }
}
