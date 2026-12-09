package com.codescene.jetbrains.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUtilsTest {
    @Test
    fun `isAceTokenConfigured returns false for empty string`() {
        assertFalse(isAceTokenConfigured(""))
    }

    @Test
    fun `isAceTokenConfigured returns false for blank string with spaces`() {
        assertFalse(isAceTokenConfigured("   "))
    }

    @Test
    fun `isAceTokenConfigured returns false for blank string with tabs`() {
        assertFalse(isAceTokenConfigured("\t\t"))
    }

    @Test
    fun `isAceTokenConfigured returns false for blank string with newlines`() {
        assertFalse(isAceTokenConfigured("\n\n"))
    }

    @Test
    fun `isAceTokenConfigured returns false for blank string with mixed whitespace`() {
        assertFalse(isAceTokenConfigured(" \t\n "))
    }

    @Test
    fun `isAceTokenConfigured returns true for valid token`() {
        assertTrue(isAceTokenConfigured("valid-token-123"))
    }

    @Test
    fun `isAceTokenConfigured returns true for token with surrounding whitespace`() {
        assertTrue(isAceTokenConfigured(" token "))
    }
}
