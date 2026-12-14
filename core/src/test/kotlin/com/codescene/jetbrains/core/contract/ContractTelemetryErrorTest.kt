package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.telemetry.telemetryErrorParams
import org.junit.Assert.assertFalse
import org.junit.Test

class ContractTelemetryErrorTest {
    private val bundle = ContractBundle.default

    @Test
    fun `the params the plugin builds match the full fixture`() {
        val fixture = bundle.wireFixture("telemetry-error-params", "full")
        val error =
            IllegalStateException(fixture.get("message").asText()).apply {
                stackTrace = arrayOf(StackTraceElement("com.codescene.jetbrains.core.Review", "run", "Review.kt", 42))
            }

        val params =
            telemetryErrorParams(
                error,
                fixture.get("context").asText(),
                fixture.get("repository-paths").map { it.asText() },
            )

        bundle.assertValidEntity("telemetry-error-params", params)
        ContractBundle.assertKebabKeys(params)
        ContractBundle.assertDeclaredFieldsMatch(fixture, params, undeclared = setOf("name", "stack"))
    }

    @Test
    fun `the params of an error without message or context validate`() {
        bundle.assertValidEntity("telemetry-error-params", telemetryErrorParams(IllegalStateException()))
    }

    @Test
    fun `the response fixtures validate`() {
        listOf("full", "minimal").forEach { variant ->
            bundle.assertValidEntity(
                "telemetry-error-response",
                bundle.wireFixture("telemetry-error-response", variant),
            )
        }
    }

    @Test
    fun `params without a name fail validation`() =
        assertFalse(
            bundle.validateEntity("telemetry-error-params", ContractBundle.mapper.createObjectNode()).isEmpty(),
        )
}
