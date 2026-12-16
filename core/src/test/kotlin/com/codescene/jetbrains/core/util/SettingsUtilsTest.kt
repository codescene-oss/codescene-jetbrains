package com.codescene.jetbrains.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUtilsTest {
    @Test
    fun `isAuthTokenConfigured returns false for empty string`() {
        assertFalse(isAuthTokenConfigured(""))
    }

    @Test
    fun `isAuthTokenConfigured returns false for blank string with spaces`() {
        assertFalse(isAuthTokenConfigured("   "))
    }

    @Test
    fun `isAuthTokenConfigured returns false for blank string with tabs`() {
        assertFalse(isAuthTokenConfigured("\t\t"))
    }

    @Test
    fun `isAuthTokenConfigured returns false for blank string with newlines`() {
        assertFalse(isAuthTokenConfigured("\n\n"))
    }

    @Test
    fun `isAuthTokenConfigured returns false for blank string with mixed whitespace`() {
        assertFalse(isAuthTokenConfigured(" \t\n "))
    }

    @Test
    fun `isAuthTokenConfigured returns true for valid token`() {
        assertTrue(isAuthTokenConfigured("valid-token-123"))
    }

    @Test
    fun `isAuthTokenConfigured returns true for token with surrounding whitespace`() {
        assertTrue(isAuthTokenConfigured(" token "))
    }
}
