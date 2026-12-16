package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.aiprompt.AiPromptTarget
import com.codescene.jetbrains.core.aiprompt.PayloadSmell
import com.codescene.jetbrains.core.aiprompt.SmellGuidance
import com.codescene.jetbrains.core.handler.ICwfActionHandler
import com.codescene.jetbrains.core.handler.routeCwfMessage
import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.AiPromptMessages
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.message.AuthMessages
import com.codescene.jetbrains.core.models.message.EditorMessages
import com.codescene.jetbrains.core.models.message.GotoFunctionLocation
import com.codescene.jetbrains.core.models.message.LifecycleMessages
import com.codescene.jetbrains.core.models.message.ObjectivesMessages
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.message.PanelMessages
import com.codescene.jetbrains.core.models.message.UnsupportedMessages
import com.codescene.jetbrains.core.models.shared.Fn
import com.codescene.jetbrains.core.models.shared.RangeCamelCase
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import io.mockk.mockk
import io.mockk.verify
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Enclosed::class)
class ContractWebviewInboundTest {
    @RunWith(Parameterized::class)
    class Inbound(
        private val messageType: String,
    ) {
        private val cwf = CwfSchemas.default
        private val json = Json { ignoreUnknownKeys = true }
        private val handler = mockk<ICwfActionHandler>(relaxed = true)

        private val sample: Sample =
            samples[messageType] ?: throw AssertionError("No sample for declared message '$messageType'")

        @Test
        fun `a sample of the message validates against the message schema`() {
            assertEquals(messageType, emptyList<ContractViolation>(), cwf.validateMessage(envelope()))
        }

        @Test
        fun `a sample of the message routes to true and reaches its handler`() {
            val message = json.decodeFromString(CwfMessage.serializer(), envelope().toString())

            val routed = routeCwfMessage(message, handler, json)

            assertTrue("$messageType was not handled", routed)
            sample.reached(handler)
        }

        @Test
        fun `a sample of the message with an injected unknown field fails the message schema`() {
            val withUnknown = envelope().put("injected-field", true)

            assertEquals(listOf("$.injected-field"), cwf.validateMessage(withUnknown).map { it.path })
        }

        private fun envelope(): ObjectNode =
            ContractBundle.mapper.createObjectNode().apply {
                put("messageType", messageType)
                sample.payload?.let { set<JsonNode>("payload", ContractBundle.mapper.readTree(it)) }
            }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun messageTypes(): List<String> = CwfSchemas.default.declaredMessageTypes()
        }
    }

    class RoutingCoverage {
        private val cwf = CwfSchemas.default
        private val json = Json { ignoreUnknownKeys = true }
        private val handler = mockk<ICwfActionHandler>(relaxed = true)

        @Test
        fun `every declared message type has a sample`() {
            val declared = cwf.declaredMessageTypes().toSet()

            assertEquals(emptySet<String>(), declared - samples.keys)
            assertEquals(emptySet<String>(), samples.keys - declared)
        }

        @Test
        fun `every message type the router dispatches on is declared except the JetBrains injected link click`() {
            val dispatched =
                listOf(LifecycleMessages.INIT.value) +
                    EditorMessages.entries.map { it.value } +
                    PanelMessages.entries.map { it.value } +
                    AuthMessages.entries.map { it.value } +
                    ObjectivesMessages.entries.map { it.value } +
                    AiPromptMessages.entries.map { it.value } +
                    UnsupportedMessages.entries.map { it.value }

            val undeclared = dispatched.toSet() - cwf.declaredMessageTypes().toSet()

            assertEquals(setOf(EditorMessages.OPEN_LINK.value), undeclared)
        }

        @Test
        fun `a message the schema does not declare is not handled`() {
            listOf(
                "code-health-details-function-selected",
                "code-health-details-function-deselected",
                LifecycleMessages.UPDATE_RENDERER.value,
                "open-login",
                "init-login",
                "unknown",
            ).forEach { type ->
                assertFalse(type, routeCwfMessage(CwfMessage(type), handler, json))
            }
        }

        @Test
        fun `init auth is handled like init home`() {
            val message =
                json.decodeFromString(
                    CwfMessage.serializer(),
                    """{"messageType":"init","payload":"auth"}""",
                )
            val routed = routeCwfMessage(message, handler, json)
            assertTrue(routed)
            verify(exactly = 1) { handler.handleInit("auth") }
        }
    }

    private class Sample(
        val payload: String?,
        val reached: (ICwfActionHandler) -> Unit,
    )

    private companion object {
        const val RANGE = """{"startLine":3,"startColumn":1,"endLine":9,"endColumn":2}"""

        val fakeFunction =
            Fn(
                name = "fakeFunction",
                range = RangeCamelCase(endLine = 9, endColumn = 2, startLine = 3, startColumn = 1),
            )

        fun unsupported(
            type: String,
            payload: String? = null,
        ) = Sample(payload) { verify(exactly = 1) { it.handleUnsupportedMessage(type) } }

        fun authMessage(
            payload: String? = null,
            message: AuthMessage,
        ) = Sample(payload) { verify(exactly = 1) { it.handleAuthMessage(message) } }

        val samples: Map<String, Sample> =
            mapOf(
                "init" to Sample("\"home\"") { verify(exactly = 1) { it.handleInit("home") } },
                "close" to unsupported("close", """{"view":"docs"}"""),
                "apply" to unsupported("apply"),
                "acknowledged" to unsupported("acknowledged"),
                "reject" to unsupported("reject"),
                "cancel" to unsupported("cancel"),
                "retry" to unsupported("retry"),
                "copyCode" to unsupported("copyCode"),
                "showDiff" to unsupported("showDiff"),
                "request-and-present-refactoring" to
                    unsupported("request-and-present-refactoring", """{"fileName":"src/file0.js"}"""),
                "goto-function-location" to
                    Sample("""{"fileName":"src/file0.js","fn":{"name":"fakeFunction","range":$RANGE}}""") {
                        verify(exactly = 1) {
                            it.handleGotoFunctionLocation(
                                GotoFunctionLocation(fileName = "src/file0.js", fn = fakeFunction),
                            )
                        }
                    },
                "open-settings" to Sample(null) { verify(exactly = 1) { it.handleOpenSettings() } },
                "open-docs-for-function" to
                    Sample(
                        """{"docType":"docs_issues_complex_method","fileName":"src/file0.js",""" +
                            """"fn":{"name":"fakeFunction","range":$RANGE}}""",
                    ) {
                        verify(exactly = 1) {
                            it.handleOpenDocs(
                                OpenDocsForFunction(
                                    docType = "docs_issues_complex_method",
                                    fileName = "src/file0.js",
                                    fn = fakeFunction,
                                ),
                            )
                        }
                    },
                "showLogoutput" to unsupported("showLogoutput"),
                "commitBaseline" to unsupported("commitBaseline", "\"HEAD\""),
                "open-code-health-view" to
                    unsupported(
                        "open-code-health-view",
                        """{"fileName":"src/file0.js",""" +
                            """"codeHealthData":{"newScore":8,"oldScore":9.5,"scoreChange":-1.5}}""",
                    ),
                "close-onboarding" to unsupported("close-onboarding", """{"userCompletedOnboarding":true}"""),
                "open-home" to unsupported("open-home"),
                "show-onboarding" to unsupported("show-onboarding"),
                "stop-analysis" to unsupported("stop-analysis"),
                "start-analysis" to unsupported("start-analysis"),
                "open-auth" to authMessage("""{"screen":"project"}""", AuthMessage.OpenAuth("project")),
                "auth-close" to authMessage(null, AuthMessage.AuthClose),
                "auth-skip-project" to authMessage(null, AuthMessage.AuthSkipProject),
                "hide-sign-in-banner" to authMessage(null, AuthMessage.HideSignInBanner),
                "auth-sign-in" to authMessage(null, AuthMessage.AuthSignIn),
                "auth-open-browser-again" to authMessage(null, AuthMessage.AuthOpenBrowserAgain),
                "auth-sign-out" to authMessage(null, AuthMessage.AuthSignOut),
                "auth-retry" to authMessage(null, AuthMessage.AuthRetry),
                "auth-select-account" to
                    authMessage(
                        """{"accountId":"account-1"}""",
                        AuthMessage.SelectAccount("account-1"),
                    ),
                "auth-link-project" to authMessage("""{"projectId":null}""", AuthMessage.LinkProject(null)),
                "auth-set-access-token" to
                    authMessage(
                        """{"token":"fake-token"}""",
                        AuthMessage.SetAccessToken("fake-token"),
                    ),
                "auth-remove-access-token" to authMessage(null, AuthMessage.AuthRemoveAccessToken),
                "auth-open-server-setting" to authMessage(null, AuthMessage.AuthOpenServerSetting),
                "auth-open-pat-page" to authMessage(null, AuthMessage.AuthOpenPatPage),
                "auth-reauthorize" to authMessage(null, AuthMessage.AuthReauthorize),
                "goal-work-session-start" to
                    Sample("""{"goalId":1}""") { verify(exactly = 1) { it.handleGoalWorkSessionStart(1L) } },
                "fix-goal" to unsupported("fix-goal", """{"goalId":1,"path":"src/file0.js"}"""),
                "open-ai-chat" to
                    Sample(
                        """{"target":{"kind":"function","fileName":"src/file0.js",""" +
                            """"fn":{"name":"fakeFunction","range":$RANGE}},""" +
                            """"smells":[{"category":"Complex Method","details":"cc = 14","line":3,"guidance":"Extract."}]}""",
                    ) {
                        verify(exactly = 1) {
                            it.handleAiPrompt(
                                AiPromptAction.OPEN_CHAT,
                                AiPromptPayload(
                                    AiPromptTarget.Function("src/file0.js", fn = fakeFunction),
                                    smells = listOf(PayloadSmell("Complex Method", "cc = 14", 3, "Extract.")),
                                ),
                            )
                        }
                    },
                "copy-ai-prompt" to
                    Sample(
                        """{"target":{"kind":"goal","goalId":1,"path":"src/file0.js"},""" +
                            """"smellGuidance":[{"category":"Complex Method","guidance":"Extract."}]}""",
                    ) {
                        verify(exactly = 1) {
                            it.handleAiPrompt(
                                AiPromptAction.COPY,
                                AiPromptPayload(
                                    AiPromptTarget.Goal(1, "src/file0.js"),
                                    smellGuidance = listOf(SmellGuidance("Complex Method", "Extract.")),
                                ),
                            )
                        }
                    },
            )
    }
}
