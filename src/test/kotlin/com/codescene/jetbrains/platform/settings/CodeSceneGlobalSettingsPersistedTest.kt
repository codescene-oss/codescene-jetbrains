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
    fun `round trip toCore and toPersisted keeps the AI prompt settings`() {
        val original =
            CodeSceneGlobalSettings(
                aiPromptEnabled = false,
                aiPromptPersonalInstructions = "Explain each step.",
                aiPromptSendToChat = "clipboard",
            )

        val restored = original.toPersisted().toCore()

        assertEquals(false, restored.aiPromptEnabled)
        assertEquals("Explain each step.", restored.aiPromptPersonalInstructions)
        assertEquals("clipboard", restored.aiPromptSendToChat)
    }

    @Test
    fun `the AI prompt settings default to no instructions and auto`() {
        val core = CodeSceneGlobalSettingsPersisted().toCore()

        assertEquals(true, core.aiPromptEnabled)
        assertEquals("", core.aiPromptPersonalInstructions)
        assertEquals("auto", core.aiPromptSendToChat)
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
