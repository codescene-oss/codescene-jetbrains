package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CodeSceneGlobalSettingsPersistedTest {
    @Test
    fun `round trip toCore and toPersisted keeps sign-in fields`() {
        val original =
            CodeSceneGlobalSettings(
                signInEnabled = true,
                signInServerUrl = "https://signin.example.com",
                signInNudgeDismissed = true,
            )

        val persisted = original.toPersisted()
        val restored = persisted.toCore()

        assertEquals(original.signInEnabled, restored.signInEnabled)
        assertEquals(original.signInServerUrl, restored.signInServerUrl)
        assertEquals(original.signInNudgeDismissed, restored.signInNudgeDismissed)
    }

    @Test
    fun `default persisted object maps to core defaults`() {
        val persisted = CodeSceneGlobalSettingsPersisted()

        val core = persisted.toCore()

        assertFalse(core.signInEnabled)
        assertEquals("", core.signInServerUrl)
        assertFalse(core.signInNudgeDismissed)
    }
}
