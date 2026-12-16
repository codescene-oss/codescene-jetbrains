package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.injectIntoContext
import com.codescene.jetbrains.core.auth.injectIntoMessage
import com.codescene.jetbrains.core.contract.WebviewPayloads.assertNoViolations
import com.codescene.jetbrains.core.contract.WebviewPayloads.bundle
import com.codescene.jetbrains.core.contract.WebviewPayloads.delta
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.view.HomeData
import com.codescene.jetbrains.core.objectives.CwfObjectives
import com.codescene.jetbrains.core.util.resolveFeatureFlags
import com.codescene.jetbrains.core.webview.encodeInitialContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractWebviewObjectivesTest {
    private val jackson = ContractBundle.mapper

    private val auth =
        INACTIVE_SNAPSHOT.copy(
            active = true,
            status = bundle.fixture("auth-status", "signed-in"),
            accounts = jackson.createArrayNode(),
            projects = jackson.createArrayNode(),
            repo = AuthRepoRef("/work/fake-repo", "fake-repo"),
        )

    private fun homeMessage() =
        WebviewPayloads.homeMessage(listOf(delta("minimal")), listOf("/work"), resolveFeatureFlags())

    @Test
    fun `home payload with each objectives snapshot fixture validates`() {
        bundle.fixtureKind("objectives-snapshot").variants.forEach { variant ->
            val snapshot = bundle.fixture("objectives-snapshot", variant)

            val payload =
                WebviewPayloads.payloadOf(
                    injectIntoMessage(homeMessage(), auth, CwfObjectives(snapshot, false, true)),
                )

            assertEquals(variant, snapshot, payload.get("objectives"))
            assertNoViolations("objectives-snapshot/$variant home", payload)
        }
    }

    @Test
    fun `loading home payload validates`() {
        val payload =
            WebviewPayloads.payloadOf(
                injectIntoMessage(homeMessage(), auth, CwfObjectives(null, true, false)),
            )

        assertTrue(payload.get("objectivesLoading").asBoolean())
        assertNoViolations("objectives loading home", payload)
    }

    @Test
    fun `initial home context with objectives validates`() {
        val snapshot = bundle.fixture("objectives-snapshot", "full")
        val context =
            encodeInitialContext(
                HomeData(analysisState = "idle", totalCount = 0, remainingCount = 0, commitBaseline = "default"),
                HomeData.serializer(),
                View.HOME,
                true,
                false,
            )

        val injected = jackson.readTree(injectIntoContext(context, auth, CwfObjectives(snapshot, true, true)))

        assertEquals(snapshot, injected.get("objectives"))
        assertNoViolations("objectives initial context", injected)
    }
}
