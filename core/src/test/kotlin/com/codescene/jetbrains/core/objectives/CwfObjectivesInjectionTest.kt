package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.injectIntoMessage
import com.codescene.jetbrains.core.cli.RpcJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CwfObjectivesInjectionTest {
    private val snapshot = RpcJson.mapper.readTree("""{"repo-root":"/r","state":"ok","objectives":[]}""")

    private fun payload(view: String = "home") =
        Json.parseToJsonElement("""{"view":"$view","featureFlags":["ide-auth"]}""").jsonObject

    private fun flags(result: JsonObject) = result["featureFlags"]!!.jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun `no snapshot and not loading leaves payload unchanged`() {
        assertEquals(payload(), withObjectives(payload(), CwfObjectives(null, false, true)))
    }

    @Test
    fun `loading only adds flag and objectivesLoading without objectives`() {
        val result = withObjectives(payload(), CwfObjectives(null, true, false))

        assertEquals(listOf("ide-auth", "ide-objectives"), flags(result))
        assertEquals(JsonPrimitive(true), result["objectivesLoading"])
        assertFalse(result.containsKey("objectives"))
    }

    @Test
    fun `snapshot adds objectives and ide-objectives only`() {
        val result = withObjectives(payload(), CwfObjectives(snapshot, false, false))

        assertEquals(listOf("ide-auth", "ide-objectives"), flags(result))
        assertEquals(Json.parseToJsonElement(snapshot.toString()), result["objectives"])
        assertFalse(result.containsKey("objectivesLoading"))
    }

    @Test
    fun `work sessions capable appends goal-work-sessions after ide-objectives`() {
        val result = withObjectives(payload(), CwfObjectives(snapshot, false, true))

        assertEquals(listOf("ide-auth", "ide-objectives", "goal-work-sessions"), flags(result))
    }

    @Test
    fun `flags are not duplicated`() {
        val once = withObjectives(payload(), CwfObjectives(snapshot, false, true))

        assertEquals(flags(once), flags(withObjectives(once, CwfObjectives(snapshot, false, true))))
    }

    @Test
    fun `never adds ide-goal-fix`() {
        val result = withObjectives(payload(), CwfObjectives(snapshot, true, true))

        assertFalse("ide-goal-fix" in flags(result))
    }

    @Test
    fun `docs payload untouched`() {
        assertEquals(payload("docs"), withObjectives(payload("docs"), CwfObjectives(snapshot, true, true)))
    }

    @Test
    fun `auth view payload untouched`() {
        assertEquals(payload("auth"), withObjectives(payload("auth"), CwfObjectives(snapshot, true, true)))
    }

    @Test
    fun `off snapshot is still injected`() {
        val off = RpcJson.mapper.readTree("""{"repo-root":"/r","state":"off","objectives":[]}""")

        val result = withObjectives(payload(), CwfObjectives(off, false, false))

        assertEquals("off", result["objectives"]!!.jsonObject["state"]!!.jsonPrimitive.content)
    }

    @Test
    fun `payload without feature flags gets a flag array`() {
        val bare = Json.parseToJsonElement("""{"view":"home"}""").jsonObject

        val result = withObjectives(bare, CwfObjectives(snapshot, false, false))

        assertEquals(JsonArray(listOf(JsonPrimitive("ide-objectives"))), result["featureFlags"])
    }

    @Test
    fun `injectIntoMessage applies objectives after auth`() {
        val auth =
            INACTIVE_SNAPSHOT.copy(active = true, status = RpcJson.mapper.readTree("""{"state":"signed-in"}"""))
        val message = """{"messageType":"update-renderer","payload":{"view":"home"}}"""

        val result = RpcJson.mapper.readTree(injectIntoMessage(message, auth, CwfObjectives(snapshot, false, true)))

        val flags = result.at("/payload/featureFlags").map { it.asText() }
        assertEquals(listOf("ide-auth", "ide-objectives", "goal-work-sessions"), flags)
        assertTrue(result.at("/payload/objectives").isObject)
    }

    @Test
    fun `injectIntoMessage without objectives is unchanged`() {
        val auth =
            INACTIVE_SNAPSHOT.copy(active = true, status = RpcJson.mapper.readTree("""{"state":"signed-in"}"""))
        val message = """{"messageType":"update-renderer","payload":{"view":"home"}}"""

        assertEquals(injectIntoMessage(message, auth), injectIntoMessage(message, auth, NO_OBJECTIVES))
    }
}
