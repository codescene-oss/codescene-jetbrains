package com.codescene.jetbrains.platform.settings.tab

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.ui.ExperimentalUI
import com.intellij.ui.components.JBScrollBar
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import javax.swing.plaf.basic.BasicScrollBarUI
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SettingsTabTest {
    private lateinit var settingsStore: CodeSceneGlobalSettingsStore
    private lateinit var settings: CodeSceneGlobalSettings
    private lateinit var mockApplication: Application
    private lateinit var tab: SettingsTab

    @Before
    fun setup() {
        settingsStore = mockk(relaxed = true)
        settings = CodeSceneGlobalSettings()
        mockApplication = mockk(relaxed = true)

        mockkStatic(ApplicationManager::class)
        mockkStatic(JBScrollBar::class)
        mockkObject(CodeSceneGlobalSettingsStore)

        every { ApplicationManager.getApplication() } returns mockApplication
        every { JBScrollBar.createUI(any(), any()) } answers { BasicScrollBarUI() }
        every { mockApplication.getService(ExperimentalUI::class.java) } returns mockk(relaxed = true)
        every { CodeSceneGlobalSettingsStore.getInstance() } returns settingsStore
        every { settingsStore.currentState() } returns settings
        every { settingsStore.getAuthToken() } returns ""

        tab = SettingsTab()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `signInServerUrl field exists in settings model`() {
        assertEquals("", settings.signInServerUrl)
        settings.signInServerUrl = "https://test.example.com"
        assertEquals("https://test.example.com", settings.signInServerUrl)
    }

    @Test
    fun `signInEnabled field exists in settings model`() {
        assertEquals(false, settings.signInEnabled)
        settings.signInEnabled = true
        assertEquals(true, settings.signInEnabled)
    }

    @Test
    fun `apply writes the token before notifying with the previous state and token`() {
        val previousStateSlot = slot<CodeSceneGlobalSettings>()
        val previousTokenSlot = slot<String>()

        tab.apply()

        verifyOrder {
            settingsStore.setAuthToken(any())
            settingsStore.notifyIfStateChanged(capture(previousStateSlot), capture(previousTokenSlot))
        }
        verify(exactly = 1) { settingsStore.setAuthToken(any()) }
        verify(exactly = 1) { settingsStore.notifyIfStateChanged(any(), any()) }
        assertEquals(settings, previousStateSlot.captured)
        assertEquals("", previousTokenSlot.captured)
    }
}
