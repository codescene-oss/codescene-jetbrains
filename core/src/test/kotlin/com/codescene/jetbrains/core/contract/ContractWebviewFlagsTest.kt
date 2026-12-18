package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.aiprompt.AI_PROMPT_FLAG
import com.codescene.jetbrains.core.contract.WebviewPayloads.assertNoViolations
import com.codescene.jetbrains.core.contract.WebviewPayloads.cwf
import com.codescene.jetbrains.core.contract.WebviewPayloads.delta
import com.codescene.jetbrains.core.contract.WebviewPayloads.docsPayload
import com.codescene.jetbrains.core.contract.WebviewPayloads.homePayload
import com.codescene.jetbrains.core.contract.WebviewPayloads.withDevModeProperty
import com.codescene.jetbrains.core.mapper.toGeneralDocsData
import com.codescene.jetbrains.core.models.CwfData
import com.codescene.jetbrains.core.util.resolveFeatureFlags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractWebviewFlagsTest {
    @Test
    fun `monitor and docs payloads carry no autoRefactor`() {
        val monitorPayload = homePayload(listOf(delta("full")))
        assertNoViolations("monitor", monitorPayload)
        assertFalse(monitorPayload.get("data").has("autoRefactor"))

        val docs = docsPayload(toGeneralDocsData(docType = "docs_issues_complex_method"))
        assertNoViolations("docs", docs)
        assertFalse(docs.get("data").has("autoRefactor"))
    }

    @Test
    fun `monitor function findings carry no refactorable-fn`() {
        val findings = homePayload(listOf(delta("full"))).at("/data/fileDeltaData/0/delta/function-level-findings")

        assertTrue(findings.size() > 0)
        findings.forEach { assertFalse(it.has("refactorable-fn")) }
    }

    @Test
    fun `every flag from resolveFeatureFlags is declared by the webview schema`() {
        val declared = cwf.declaredFeatureFlags()

        assertEquals(emptyList<String>(), resolveFeatureFlags().filterNot { it in declared })
    }

    @Test
    fun `the ai-prompt flag is declared by the webview schema`() {
        assertTrue(AI_PROMPT_FLAG in cwf.declaredFeatureFlags())
    }

    @Test
    fun `view data built with resolved flags validates`() {
        assertNoViolations("home", homePayload(listOf(delta("full"))))
    }

    @Test
    fun `the removed ace status indicator flag is not sent`() {
        assertFalse("ace-status-indicator" in resolveFeatureFlags())
    }

    @Test
    fun `the default CwfData feature flags are declared by the webview schema`() {
        val undeclared = CwfData<Unit>(view = "docs").featureFlags.filterNot { it in cwf.declaredFeatureFlags() }

        assertEquals(emptyList<String>(), undeclared)
    }

    @Test
    fun `docs view data uses feature flags the schema declares`() {
        val flags = docsPayload(toGeneralDocsData(docType = "docs_general_code_health")).get("featureFlags")

        assertEquals(emptyList<String>(), flags.map { it.asText() }.filterNot { it in cwf.declaredFeatureFlags() })
    }

    @Test
    fun `devmode serializes as the schema boolean for every property value`() {
        withDevModeProperty("true", "false", "TRUE", "yes", "") { value ->
            val payload = docsPayload(toGeneralDocsData("docs_general_code_health"))

            assertTrue("'$value'", payload.get("devmode").isBoolean)
            assertEquals("'$value'", value.toBoolean(), payload.get("devmode").asBoolean())
            assertNoViolations("'$value'", payload)
        }
    }

    @Test
    fun `devmode serializes as a boolean when no system property is set`() {
        withDevModeProperty(null) {
            val payload = homePayload(listOf(delta("minimal")))

            assertTrue(payload.get("devmode").isBoolean)
            assertNoViolations("no property", payload)
        }
    }
}
