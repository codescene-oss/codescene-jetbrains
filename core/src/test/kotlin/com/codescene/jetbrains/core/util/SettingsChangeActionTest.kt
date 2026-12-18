package com.codescene.jetbrains.core.util

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsChangeActionTest {
    @Test
    fun `returns refresh code vision when code lenses changed`() {
        val oldState = CodeSceneGlobalSettings(enableCodeLenses = true)
        val newState = oldState.copy(enableCodeLenses = false)

        val result = resolveSettingsChangeActions(oldState, newState)

        assertEquals(listOf(SettingsChangeAction.RefreshCodeVision), result)
    }

    @Test
    fun `setting or removing the token refreshes the webviews`() {
        val oldState = CodeSceneGlobalSettings(authTokenConfigured = false)
        val newState = oldState.copy(authTokenConfigured = true)

        assertEquals(listOf(SettingsChangeAction.RefreshWebviews), resolveSettingsChangeActions(oldState, newState))
        assertEquals(listOf(SettingsChangeAction.RefreshWebviews), resolveSettingsChangeActions(newState, oldState))
    }

    @Test
    fun `turning the AI prompt setting on or off refreshes the webviews`() {
        val oldState = CodeSceneGlobalSettings(aiPromptEnabled = true)
        val newState = oldState.copy(aiPromptEnabled = false)

        assertEquals(listOf(SettingsChangeAction.RefreshWebviews), resolveSettingsChangeActions(oldState, newState))
        assertEquals(listOf(SettingsChangeAction.RefreshWebviews), resolveSettingsChangeActions(newState, oldState))
    }

    @Test
    fun `notice shown with consent starts the telemetry session`() {
        val oldState = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = false)
        val newState = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)

        assertTrue(SettingsChangeAction.StartTelemetrySession in resolveSettingsChangeActions(oldState, newState))
    }

    @Test
    fun `consent given after the notice starts the telemetry session`() {
        val oldState = CodeSceneGlobalSettings(telemetryConsentGiven = false, telemetryNoticeShown = true)
        val newState = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)

        assertTrue(SettingsChangeAction.StartTelemetrySession in resolveSettingsChangeActions(oldState, newState))
    }

    @Test
    fun `already allowed or becoming disallowed does not start a session`() {
        val allowed = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)
        val revoked = CodeSceneGlobalSettings(telemetryConsentGiven = false, telemetryNoticeShown = true)

        assertFalse(SettingsChangeAction.StartTelemetrySession in resolveSettingsChangeActions(allowed, allowed.copy()))
        assertFalse(SettingsChangeAction.StartTelemetrySession in resolveSettingsChangeActions(allowed, revoked))
    }
}
