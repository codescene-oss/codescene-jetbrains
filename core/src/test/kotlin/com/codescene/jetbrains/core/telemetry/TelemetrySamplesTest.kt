package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.util.repositoryRoot
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetrySamplesTest {
    private fun samplesDir(): File = File(repositoryRoot(), "src/main/resources/telemetrySamples")

    @Test
    fun `there is exactly one sample per sendable event`() =
        assertEquals(
            TelemetryVocabulary.SENDABLE.map { it.replace('/', '-') + ".json" }.toSet(),
            samplesDir().list()!!.toSet(),
        )

    @Test
    fun `each sample names its event and is a valid kebab-case TelemetryEvent`() {
        val mapper = ContractBundle.mapper
        TelemetryVocabulary.SENDABLE.forEach { name ->
            val fileName = name.replace('/', '-') + ".json"
            val file = File(samplesDir(), fileName)
            val node = mapper.readTree(file)

            assertEquals("jetbrains/$name", node.get("event-name").asText())
            ContractBundle.default.assertValid("telemetry-event.json", "TelemetryEvent", node)
            ContractBundle.assertKebabKeys(node)

            assertNull(node.get("device-id"))
            assertNull(node.get("user-id"))
            assertNull(node.get("url"))
        }
    }
}
