package com.codescene.jetbrains.core.util

import com.codescene.jetbrains.core.models.settings.AceStatus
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
    fun `returns ace status actions when ace status changed`() {
        val oldState = CodeSceneGlobalSettings(aceStatus = AceStatus.DEACTIVATED)
        val newState = oldState.copy().also { it.aceStatus = AceStatus.SIGNED_IN }

        val result = resolveSettingsChangeActions(oldState, newState, aceEnabled = true)

        assertEquals(2, result.size)
        assertEquals(SettingsChangeAction.RefreshAceUI(true), result[0])
        assertEquals(SettingsChangeAction.PublishAceStatusChange, result[1])
    }

    @Test
    fun `returns refresh ace ui when auth token configured flag changed`() {
        val oldState = CodeSceneGlobalSettings(aceTokenConfigured = false)
        val newState = oldState.copy(aceTokenConfigured = true)

        val result = resolveSettingsChangeActions(oldState, newState, aceEnabled = true)

        assertEquals(
            listOf(
                SettingsChangeAction.RefreshAceUI(true),
                SettingsChangeAction.UpdateStatusBarWidget,
            ),
            result,
        )
    }

    @Test
    fun `returns refresh ace ui when auth token value changed`() {
        val state = CodeSceneGlobalSettings(aceTokenConfigured = true)
        val result = resolveSettingsChangeActions(state, state, aceAuthTokenChanged = true, aceEnabled = true)

        assertEquals(
            listOf(
                SettingsChangeAction.RefreshAceUI(true),
                SettingsChangeAction.UpdateStatusBarWidget,
            ),
            result,
        )
    }

    @Test
    fun `returns all actions in expected order when multiple fields change`() {
        val oldState =
            CodeSceneGlobalSettings(
                enableCodeLenses = true,
                aceTokenConfigured = false,
                aceStatus = AceStatus.DEACTIVATED,
            )
        val newState =
            oldState.copy(
                enableCodeLenses = false,
                aceTokenConfigured = true,
            ).also { it.aceStatus = AceStatus.OFFLINE }

        val result = resolveSettingsChangeActions(oldState, newState, aceEnabled = true)

        assertEquals(
            listOf(
                SettingsChangeAction.RefreshCodeVision,
                SettingsChangeAction.RefreshAceUI(true),
                SettingsChangeAction.PublishAceStatusChange,
                SettingsChangeAction.RefreshAceUI(true),
                SettingsChangeAction.UpdateStatusBarWidget,
            ),
            result,
        )
    }

    @Test
    fun `only code vision refresh is emitted when ACE is unavailable`() {
        val oldState =
            CodeSceneGlobalSettings(
                enableCodeLenses = true,
                aceTokenConfigured = false,
                aceStatus = AceStatus.DEACTIVATED,
            )
        val newState =
            oldState.copy(
                enableCodeLenses = false,
                aceTokenConfigured = true,
            ).also { it.aceStatus = AceStatus.SIGNED_IN }

        val result = resolveSettingsChangeActions(oldState, newState, aceAuthTokenChanged = true, aceEnabled = false)

        assertEquals(listOf(SettingsChangeAction.RefreshCodeVision), result)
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
