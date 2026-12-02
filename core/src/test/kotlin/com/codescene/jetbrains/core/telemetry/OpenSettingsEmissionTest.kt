package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.util.mainSourcesContaining
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenSettingsEmissionTest {
    @Test
    fun `OPEN_SETTINGS is emitted only from CwfActionLogic`() {
        assertEquals(
            listOf("core/src/main/kotlin/com/codescene/jetbrains/core/handler/CwfActionLogic.kt"),
            mainSourcesContaining("TelemetryEvents.OPEN_SETTINGS"),
        )
    }

    @Test
    fun `telemetryForOpenSettings is called from all open-settings call sites`() {
        assertEquals(
            listOf(
                "core/src/main/kotlin/com/codescene/jetbrains/core/handler/CwfActionLogic.kt",
                "src/main/kotlin/com/codescene/jetbrains/platform/actions/ShowSettingsAction.kt",
                "src/main/kotlin/com/codescene/jetbrains/platform/webview/handler/CwfMessageHandler.kt",
            ),
            mainSourcesContaining("telemetryForOpenSettings(").sorted(),
        )
    }
}
