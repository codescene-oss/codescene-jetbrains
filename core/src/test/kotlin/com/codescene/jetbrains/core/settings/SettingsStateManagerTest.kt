package com.codescene.jetbrains.core.settings

import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.models.settings.AceStatus
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.Constants.CODESCENE_SERVER_URL
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsStateManagerTest {
    private lateinit var manager: SettingsStateManager
    private lateinit var listener: ISettingsChangeListener

    @Before
    fun setUp() {
        manager = SettingsStateManager()
        listener = mockk(relaxed = true)
        manager.addSettingsChangeListener(listener)
    }

    @Test
    fun `new manager has default CodeSceneGlobalSettings`() {
        val fresh = SettingsStateManager()
        val s = fresh.getState()
        assertEquals(CODESCENE_SERVER_URL, s.serverUrl)
        assertTrue(s.enableCodeLenses)
        assertFalse(s.previewCodeHealthGate)
        assertTrue(s.telemetryConsentGiven)
        assertFalse(s.telemetryNoticeShown)
        assertEquals(CodeSceneGlobalSettings.CURRENT_SETTINGS_VERSION, s.version)
    }

    @Test
    fun `loadState with null version migrates telemetry consent off and sets version`() {
        val legacy =
            CodeSceneGlobalSettings(
                telemetryConsentGiven = true,
                telemetryNoticeShown = true,
                version = null,
            )

        manager.loadState(legacy)

        val loaded = manager.getState()
        assertFalse(loaded.telemetryConsentGiven)
        assertTrue(loaded.telemetryNoticeShown)
        assertEquals(CodeSceneGlobalSettings.CURRENT_SETTINGS_VERSION, loaded.version)
    }

    @Test
    fun `loadState with version skips telemetry migration`() {
        val persisted =
            CodeSceneGlobalSettings(
                telemetryConsentGiven = true,
                version = CodeSceneGlobalSettings.CURRENT_SETTINGS_VERSION,
            )

        manager.loadState(persisted)

        assertTrue(manager.getState().telemetryConsentGiven)
    }

    @Test
    fun `updateTelemetryConsent updates state and notifies listeners`() {
        manager.updateTelemetryConsent(true)
        assertTrue(manager.getState().telemetryConsentGiven)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }

        manager.updateTelemetryConsent(false)
        assertFalse(manager.getState().telemetryConsentGiven)
        verify(exactly = 2) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `updateTelemetryNoticeShown updates state and notifies listeners`() {
        manager.updateTelemetryNoticeShown(true)
        assertTrue(manager.getState().telemetryNoticeShown)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }

        manager.updateTelemetryNoticeShown(false)
        assertFalse(manager.getState().telemetryNoticeShown)
        verify(exactly = 2) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `loadState notifies listeners with old and new state`() {
        val newState = CodeSceneGlobalSettings(serverUrl = "https://custom.example.com")

        manager.loadState(newState)

        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }
        assertEquals("https://custom.example.com", manager.getState().serverUrl)
    }

    @Test
    fun `removeSettingsChangeListener stops notifications`() {
        manager.removeSettingsChangeListener(listener)

        manager.loadState(CodeSceneGlobalSettings(serverUrl = "https://other.com"))

        verify(exactly = 0) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `updateAceStatus notifies listeners and updates state`() {
        manager.updateAceStatus(AceStatus.SIGNED_IN)

        assertEquals(AceStatus.SIGNED_IN, manager.getState().aceStatus)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `updateAceAcknowledged notifies listeners and updates state`() {
        assertFalse(manager.getState().aceAcknowledged)

        manager.updateAceAcknowledged(true)

        assertTrue(manager.getState().aceAcknowledged)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `updateAceTokenConfigured notifies listeners and updates state`() {
        assertFalse(manager.getState().aceTokenConfigured)

        manager.updateAceTokenConfigured(true)

        assertTrue(manager.getState().aceTokenConfigured)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }

        manager.updateAceTokenConfigured(false)

        assertFalse(manager.getState().aceTokenConfigured)
        verify(exactly = 2) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `notifyIfStateChanged does nothing when state is unchanged`() {
        val snapshot = manager.currentState().copy()

        manager.notifyIfStateChanged(snapshot)

        verify(exactly = 0) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `notifyIfStateChanged fires when state has changed`() {
        val snapshot = manager.currentState().copy()
        manager.getState().serverUrl = "https://changed.com"

        manager.notifyIfStateChanged(snapshot)

        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `multiple listeners all receive notifications`() {
        val second = mockk<ISettingsChangeListener>(relaxed = true)
        manager.addSettingsChangeListener(second)

        manager.updateAceStatus(AceStatus.ERROR)

        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }
        verify(exactly = 1) { second.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `new manager has default sign-in fields`() {
        val fresh = SettingsStateManager()
        val s = fresh.getState()
        assertFalse(s.signInEnabled)
        assertEquals("", s.signInServerUrl)
        assertFalse(s.signInNudgeDismissed)
    }

    @Test
    fun `updateSignInNudgeDismissed updates state and notifies listeners`() {
        assertFalse(manager.getState().signInNudgeDismissed)

        manager.updateSignInNudgeDismissed(true)

        assertTrue(manager.getState().signInNudgeDismissed)
        verify(exactly = 1) { listener.onSettingsChanged(any(), any(), any()) }

        manager.updateSignInNudgeDismissed(false)

        assertFalse(manager.getState().signInNudgeDismissed)
        verify(exactly = 2) { listener.onSettingsChanged(any(), any(), any()) }
    }

    @Test
    fun `loadState keeps new sign-in fields`() {
        val withSignIn =
            CodeSceneGlobalSettings(
                signInEnabled = true,
                signInServerUrl = "https://example.com",
                signInNudgeDismissed = true,
            )

        manager.loadState(withSignIn)

        val loaded = manager.getState()
        assertTrue(loaded.signInEnabled)
        assertEquals("https://example.com", loaded.signInServerUrl)
        assertTrue(loaded.signInNudgeDismissed)
    }
}
