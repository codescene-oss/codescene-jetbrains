package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.aiprompt.AiPromptTarget
import com.codescene.jetbrains.core.aiprompt.FnToRefactor
import com.codescene.jetbrains.core.aiprompt.FnToRefactorRange
import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.EditorMessages
import com.codescene.jetbrains.core.models.message.LifecycleMessages
import com.codescene.jetbrains.core.models.message.PanelMessages
import com.codescene.jetbrains.core.models.message.UnsupportedMessages
import io.mockk.mockk
import io.mockk.verify
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class CwfMessageRouterTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val handler = mockk<ICwfActionHandler>(relaxed = true)

    private fun decoded(payload: String) = json.parseToJsonElement(payload)

    @Test
    fun `routes copy-ai-prompt for a file`() {
        val ok =
            routeCwfMessage(
                CwfMessage("copy-ai-prompt", decoded("""{"target":{"kind":"file","fileName":"a.kt"}}""")),
                handler,
                json,
            )

        assertEquals(true, ok)
        verify(
            exactly = 1,
        ) { handler.handleAiPrompt(AiPromptAction.COPY, AiPromptPayload(AiPromptTarget.File("a.kt"))) }
    }

    @Test
    fun `routes open-ai-chat with a function to refactor and unknown keys`() {
        val payload =
            """{"target":{"kind":"function","fileName":"a.kt","fnToRefactor":{"name":"f","body":"x","function-type":"t",
               "file-type":"kt","range":{"start-line":4,"start-column":1,"end-line":8,"end-column":1},
               "refactoring-targets":[]}},"extra":1}"""

        val ok = routeCwfMessage(CwfMessage("open-ai-chat", decoded(payload)), handler, json)

        assertEquals(true, ok)
        val target = AiPromptTarget.Function("a.kt", fnToRefactor = FnToRefactor("f", FnToRefactorRange(4, 8)))
        verify(exactly = 1) { handler.handleAiPrompt(AiPromptAction.OPEN_CHAT, AiPromptPayload(target)) }
    }

    @Test
    fun `an ai prompt message without a payload is not processed`() {
        assertEquals(false, routeCwfMessage(CwfMessage("open-ai-chat", null), handler, json))
        assertEquals(false, routeCwfMessage(CwfMessage("copy-ai-prompt", null), handler, json))
    }

    @Test
    fun `routes init message`() {
        val ok =
            routeCwfMessage(
                CwfMessage(LifecycleMessages.INIT.value, JsonPrimitive("payload")),
                handler,
                json,
            )
        assertEquals(true, ok)
        verify(exactly = 1) { handler.handleInit("payload") }
    }

    @Test
    fun `routes open link message with payload`() {
        val ok =
            routeCwfMessage(
                CwfMessage(EditorMessages.OPEN_LINK.value, JsonPrimitive("https://codescene.io")),
                handler,
                json,
            )
        assertEquals(true, ok)
        verify(exactly = 1) { handler.handleOpenUrl("https://codescene.io") }
    }

    @Test
    fun `returns false for open link without payload`() {
        val ok = routeCwfMessage(CwfMessage(EditorMessages.OPEN_LINK.value, null), handler, json)
        assertEquals(false, ok)
    }

    @Test
    fun `routes the retired ACE panel messages as unsupported`() {
        val retired =
            listOf(
                UnsupportedMessages.APPLY,
                UnsupportedMessages.CANCEL,
                UnsupportedMessages.CLOSE,
                UnsupportedMessages.RETRY,
                UnsupportedMessages.REJECT,
                UnsupportedMessages.COPY_CODE,
                UnsupportedMessages.ACKNOWLEDGED,
                UnsupportedMessages.REQUEST_AND_PRESENT_REFACTORING,
                UnsupportedMessages.SHOW_DIFF,
            ).map { it.value }

        retired.forEach { type ->
            assertEquals(type, true, routeCwfMessage(CwfMessage(type, JsonPrimitive("ignored")), handler, json))
            verify(exactly = 1) { handler.handleUnsupportedMessage(type) }
        }
    }

    @Test
    fun `routes goto function location with valid payload`() {
        val payload = json.parseToJsonElement("""{"fileName":"a.kt","fn":null}""")
        val ok = routeCwfMessage(CwfMessage(EditorMessages.GOTO_FUNCTION_LOCATION.value, payload), handler, json)
        assertEquals(true, ok)
        verify(exactly = 1) { handler.handleGotoFunctionLocation(any()) }
    }

    @Test
    fun `routes docs requests with valid payload`() {
        val docsPayload = json.parseToJsonElement("""{"docType":"x","fileName":"a.kt","fn":null}""")

        assertEquals(
            true,
            routeCwfMessage(CwfMessage(PanelMessages.OPEN_DOCS_FOR_FUNCTION.value, docsPayload), handler, json),
        )

        verify(exactly = 1) { handler.handleOpenDocs(any()) }
    }

    @Test
    fun `returns false for unknown message`() {
        val ok = routeCwfMessage(CwfMessage("unknown", null), handler, json)
        assertEquals(false, ok)
    }

    @Test
    fun `routes goal work session start with its goal id`() {
        val ok =
            routeCwfMessage(
                CwfMessage("goal-work-session-start", Json.parseToJsonElement("""{"goalId":7}""")),
                handler,
                json,
            )
        assertEquals(true, ok)
        verify(exactly = 1) { handler.handleGoalWorkSessionStart(7L) }
    }

    @Test
    fun `goal work session start without payload is not routed`() {
        val ok = routeCwfMessage(CwfMessage("goal-work-session-start"), handler, json)
        assertEquals(false, ok)
        verify(exactly = 0) { handler.handleGoalWorkSessionStart(any()) }
    }
}
