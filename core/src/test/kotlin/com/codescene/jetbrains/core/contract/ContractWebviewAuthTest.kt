package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.codescene.jetbrains.core.auth.AuthSurface
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.authViewMessage
import com.codescene.jetbrains.core.auth.injectIntoContext
import com.codescene.jetbrains.core.auth.injectIntoMessage
import com.codescene.jetbrains.core.auth.monitorMessage
import com.codescene.jetbrains.core.contract.WebviewPayloads.assertNoViolations
import com.codescene.jetbrains.core.contract.WebviewPayloads.bundle
import com.codescene.jetbrains.core.contract.WebviewPayloads.cwf
import com.codescene.jetbrains.core.contract.WebviewPayloads.delta
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.view.HomeData
import com.codescene.jetbrains.core.util.resolveFeatureFlags
import com.codescene.jetbrains.core.webview.encodeInitialContext
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractWebviewAuthTest {
    private val jackson = ContractBundle.mapper

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    @Test
    fun `active home payload with auth status validates`() {
        bundle.fixtureKind("auth-status").variants.forEach { variant ->
            val status = fixture("auth-status", variant)
            val snapshot =
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    accounts = jackson.createArrayNode(),
                    projects = jackson.createArrayNode(),
                    repo = AuthRepoRef("/workspace/repo", "repo"),
                    linkedProject = null,
                    projectSource = null,
                    projectReason = "repository-unknown",
                    projectCandidates = jackson.createArrayNode(),
                    surface = AuthSurface.MONITOR,
                    step = "summary",
                    context = "manual",
                    syncing = false,
                    signInBannerHidden = false,
                )

            val message =
                WebviewPayloads.homeMessage(listOf(delta("minimal")), listOf("/workspace"), resolveFeatureFlags())
            val injected = injectIntoMessage(message, snapshot)
            val payload = WebviewPayloads.payloadOf(injected)

            assertEquals("$variant: view should be home", "home", payload.get("view").asText())
            assertTrue("$variant: auth field should be present", payload.has("auth"))
            assertTrue("$variant: authFlow field should be present", payload.has("authFlow"))
            assertNoViolations("auth-status/$variant home", payload)
        }
    }

    @Test
    fun `active docs payload validates`() {
        bundle.fixtureKind("auth-status").variants.forEach { variant ->
            val status = fixture("auth-status", variant)
            val snapshot =
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    surface = AuthSurface.MONITOR,
                )

            val docsData = WebviewPayloads.docsDataFromReview("full")
            val message = WebviewPayloads.documentationMapper.toMessage(docsData, devmode = false)
            val injected = injectIntoMessage(message, snapshot)
            val payload = WebviewPayloads.payloadOf(injected)

            assertEquals("$variant: view should be docs", "docs", payload.get("view").asText())
            assertTrue("$variant: auth field should be present", payload.has("auth"))
            assertNoViolations("auth-status/$variant docs", payload)
        }
    }

    @Test
    fun `authViewMessage validates as AuthContextViewProps`() {
        bundle.fixtureKind("auth-status").variants.forEach { variant ->
            val status = fixture("auth-status", variant)
            if (status.get("state")?.asText() == "signed-out") return@forEach

            val snapshot =
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    surface = AuthSurface.AUTH,
                )

            val message = authViewMessage(snapshot, devmode = false, featureFlags = emptyList())
            val payload = WebviewPayloads.payloadOf(message)

            assertEquals("$variant: view should be auth", "auth", payload.get("view").asText())
            assertEquals("$variant: ideType should be JetBrains", "JetBrains", payload.get("ideType").asText())
            assertTrue("$variant: pro should be true", payload.get("pro").asBoolean())
            assertFalse("$variant: data should not be present", payload.has("data"))
            assertNoViolations("auth-status/$variant authView", payload)
        }
    }

    @Test
    fun `injected initial home context validates`() {
        bundle.fixtureKind("auth-status").variants.forEach { variant ->
            val status = fixture("auth-status", variant)
            val snapshot =
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                )

            val validHomeData =
                HomeData(
                    analysisState = "idle",
                    totalCount = 0,
                    remainingCount = 0,
                    commitBaseline = "default",
                )
            val baseContext = encodeInitialContext(validHomeData, HomeData.serializer(), View.HOME, true, false)
            val injected = injectIntoContext(baseContext, snapshot)
            val contextObj = jackson.readTree(injected)

            assertEquals("$variant: view should be home", "home", contextObj.get("view").asText())
            assertTrue("$variant: auth field should be present", contextObj.has("auth"))
            assertTrue("$variant: authFlow field should be present", contextObj.has("authFlow"))
            assertNoViolations("auth-status/$variant initial context", contextObj)
        }
    }

    @Test
    fun `every step and context combination of authFlow validates`() {
        val steps = listOf("summary", "resolving", "pick-account", "pick-project")
        val contexts = listOf("sign-in", "manual")

        steps.forEach { step ->
            contexts.forEach { context ->
                val status = fixture("auth-status", "signed-in")
                val snapshot =
                    INACTIVE_SNAPSHOT.copy(
                        active = true,
                        status = status,
                        step = step,
                        context = context,
                    )

                val message =
                    WebviewPayloads.homeMessage()
                val injected = injectIntoMessage(message, snapshot)
                val payload = WebviewPayloads.payloadOf(injected)

                assertEquals("step=$step context=$context: view", "home", payload.get("view").asText())
                val authFlow = payload.get("authFlow")
                assertNotNull("step=$step context=$context: authFlow present", authFlow)
                assertEquals("step=$step context=$context: step", step, authFlow.get("step").asText())
                assertEquals("step=$step context=$context: context", context, authFlow.get("context").asText())
                assertNoViolations("step=$step context=$context", payload)
            }
        }
    }

    @Test
    fun `authFlow with candidates from project-link fixtures validates`() {
        val linkVariants = bundle.fixtureKind("project-link").variants
        linkVariants.forEach { linkVariant ->
            val linkFixture = fixture("project-link", linkVariant)
            val candidates = linkFixture.get("project-candidates") ?: jackson.createArrayNode()
            val reason = linkFixture.get("reason")?.asText()

            val status = fixture("auth-status", "signed-in")
            val snapshot =
                INACTIVE_SNAPSHOT.copy(
                    active = true,
                    status = status,
                    projectCandidates = candidates,
                    projectReason = reason,
                )

            val message =
                WebviewPayloads.homeMessage()
            val injected = injectIntoMessage(message, snapshot)
            val payload = WebviewPayloads.payloadOf(injected)

            assertNoViolations("project-link/$linkVariant", payload)
        }
    }

    @Test
    fun `payload that keeps ace-credential fails to validate`() {
        val status = fixture("auth-status", "signed-in")
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = status,
            )

        val message =
            WebviewPayloads.homeMessage()
        val injected = injectIntoMessage(message, snapshot)
        val payload = WebviewPayloads.payloadOf(injected) as ObjectNode

        ((payload.get("auth") as ObjectNode).get("status") as ObjectNode).put("ace-credential", true)

        val violations = cwf.validateView(payload)
        assertTrue(
            "Should have violations due to ace-credential",
            violations.isNotEmpty(),
        )
    }

    @Test
    fun `ide-auth is a declared feature flag`() {
        val flags = cwf.declaredFeatureFlags()
        assertTrue("ide-auth should be declared", flags.contains("ide-auth"))
    }

    @Test
    fun `inactive injection leaves home payload byte-identical`() {
        val message = WebviewPayloads.homeMessage(listOf(delta("minimal")))

        val injected = injectIntoMessage(message, INACTIVE_SNAPSHOT)

        assertEquals("Inactive injection should be byte-identical", message, injected)
    }

    @Test
    fun `inactive injection leaves docs payload byte-identical`() {
        val docsData = WebviewPayloads.docsDataFromReview("full")
        val message = WebviewPayloads.documentationMapper.toMessage(docsData, devmode = false)

        val injected = injectIntoMessage(message, INACTIVE_SNAPSHOT)

        assertEquals("Inactive injection should be byte-identical", message, injected)
    }

    @Test
    fun `monitor message on the auth surface equals authViewMessage and validates`() {
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = fixture("auth-status", "signed-in"),
                surface = AuthSurface.AUTH,
            )

        val message =
            monitorMessage(snapshot, WebviewPayloads.homeMessage(), devmode = false, featureFlags = emptyList())

        assertEquals(authViewMessage(snapshot, devmode = false, featureFlags = emptyList()), message)
        val payload = WebviewPayloads.payloadOf(message)
        assertEquals("auth", payload.get("view").asText())
        assertNoViolations("monitor auth surface", payload)
    }

    @Test
    fun `monitor message on the monitor surface stays the home message`() {
        val home = WebviewPayloads.homeMessage()
        val snapshot =
            INACTIVE_SNAPSHOT.copy(
                active = true,
                status = fixture("auth-status", "signed-in"),
                surface = AuthSurface.MONITOR,
            )

        assertEquals(home, monitorMessage(snapshot, home, devmode = false, featureFlags = emptyList()))
    }

    @Test
    fun `posting the home message with an inactive snapshot is byte-identical`() {
        val home = WebviewPayloads.homeMessage()
        val inactiveOnAuth = INACTIVE_SNAPSHOT.copy(surface = AuthSurface.AUTH)

        val message = monitorMessage(inactiveOnAuth, home, devmode = false, featureFlags = emptyList())

        assertEquals(home, message)
        assertEquals(home, injectIntoMessage(message, inactiveOnAuth))
    }
}
