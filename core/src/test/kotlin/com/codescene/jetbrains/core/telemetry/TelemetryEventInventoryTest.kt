package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.util.TelemetryEvents
import com.codescene.jetbrains.core.util.mainKotlinSources
import com.codescene.jetbrains.core.util.mainSourcesContaining
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Test

class TelemetryEventInventoryTest {
    private fun declared(): Map<String, String> =
        TelemetryEvents::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .associate { it.name to it.get(null) as String }

    @Test
    fun `TelemetryEvents declares exactly the pinned vocabulary`() =
        assertEquals(TelemetryVocabulary.ALL, declared().values.toSet())

    @Test
    fun `no main source logs a telemetry event by string literal`() =
        assertEquals(
            emptyList<String>(),
            mainKotlinSources()
                .filter {
                    Regex("""logUsage\(\s*"""").containsMatchIn(it.readText())
                }.map { it.name },
        )

    @Test
    fun `every declared event is referenced from main sources`() =
        assertEquals(
            emptyList<String>(),
            declared().keys.filter { name ->
                mainSourcesContaining("TelemetryEvents.$name").none { !it.endsWith("util/TelemetryEvents.kt") }
            },
        )
}
