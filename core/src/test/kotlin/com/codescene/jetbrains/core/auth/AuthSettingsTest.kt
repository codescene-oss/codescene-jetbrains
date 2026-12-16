package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSettingsTest {
    @Test
    fun `blankToNull returns null for empty string`() {
        assertNull(blankToNull(""))
    }

    @Test
    fun `blankToNull returns null for whitespace string`() {
        assertNull(blankToNull("  "))
    }

    @Test
    fun `blankToNull trims and returns padded URL`() {
        assertEquals("https://example.com", blankToNull("  https://example.com  "))
    }

    @Test
    fun `authConfiguration returns null for blank server URL`() {
        val snapshot = AuthSettingsSnapshot(signInEnabled = true, serverUrl = "", accessToken = "token")
        val (serverUrl, token) = authConfiguration(snapshot)
        assertNull(serverUrl)
        assertEquals("token", token)
    }

    @Test
    fun `authConfiguration returns null for blank token`() {
        val snapshot = AuthSettingsSnapshot(signInEnabled = true, serverUrl = "https://example.com", accessToken = "")
        val (serverUrl, token) = authConfiguration(snapshot)
        assertEquals("https://example.com", serverUrl)
        assertNull(token)
    }

    @Test
    fun `authConfiguration returns both values when filled`() {
        val snapshot =
            AuthSettingsSnapshot(signInEnabled = true, serverUrl = "https://example.com", accessToken = "token123")
        val (serverUrl, token) = authConfiguration(snapshot)
        assertEquals("https://example.com", serverUrl)
        assertEquals("token123", token)
    }

    @Test
    fun `authConfiguration trims values`() {
        val snapshot =
            AuthSettingsSnapshot(signInEnabled = true, serverUrl = "  https://example.com  ", accessToken = "  token  ")
        val (serverUrl, token) = authConfiguration(snapshot)
        assertEquals("https://example.com", serverUrl)
        assertEquals("token", token)
    }

    @Test
    fun `isAuthSettingsChange detects signInEnabled change`() {
        val old = CodeSceneGlobalSettings(signInEnabled = false)
        val new = CodeSceneGlobalSettings(signInEnabled = true)
        assertTrue(isAuthSettingsChange(old, new, tokenChanged = false))
    }

    @Test
    fun `isAuthSettingsChange detects signInServerUrl change`() {
        val old = CodeSceneGlobalSettings(signInServerUrl = "https://old.com")
        val new = CodeSceneGlobalSettings(signInServerUrl = "https://new.com")
        assertTrue(isAuthSettingsChange(old, new, tokenChanged = false))
    }

    @Test
    fun `isAuthSettingsChange detects authTokenConfigured change`() {
        val old = CodeSceneGlobalSettings(authTokenConfigured = false)
        val new = CodeSceneGlobalSettings(authTokenConfigured = true)
        assertTrue(isAuthSettingsChange(old, new, tokenChanged = false))
    }

    @Test
    fun `isAuthSettingsChange detects tokenChanged flag`() {
        val old = CodeSceneGlobalSettings()
        val new = CodeSceneGlobalSettings()
        assertTrue(isAuthSettingsChange(old, new, tokenChanged = true))
    }

    @Test
    fun `isAuthSettingsChange returns false for unrelated changes`() {
        val old = CodeSceneGlobalSettings(enableCodeLenses = false)
        val new = CodeSceneGlobalSettings(enableCodeLenses = true)
        assertFalse(isAuthSettingsChange(old, new, tokenChanged = false))
    }

    @Test
    fun `isAuthSettingsChange returns false when nothing changed`() {
        val old = CodeSceneGlobalSettings()
        val new = CodeSceneGlobalSettings()
        assertFalse(isAuthSettingsChange(old, new, tokenChanged = false))
    }
}
