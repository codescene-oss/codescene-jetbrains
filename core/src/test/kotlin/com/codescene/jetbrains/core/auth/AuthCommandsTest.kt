package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthCommandsTest {
    private fun status(variant: String): JsonNode = ContractBundle.default.fixture("auth-status", variant)

    @Test
    fun `inactive message text`() {
        assertEquals(
            "Browser sign-in is experimental. Turn on Settings › Tools › CodeScene › Browser sign-in to use it.",
            INACTIVE_MESSAGE,
        )
    }

    @Test
    fun `sign out with oauth logs out`() {
        assertEquals(SignOutResult.Logout, signOutResult(true, status("signed-in")))
    }

    @Test
    fun `sign out with setting token explains how to remove it`() {
        assertEquals(
            SignOutResult.Message(
                "You are signed in with a personal access token. " +
                    "Remove the Auth Token in Settings › Tools › CodeScene to sign out.",
            ),
            signOutResult(true, status("signed-in-setting-token-onprem")),
        )
    }

    @Test
    fun `sign out with env token explains how to unset it`() {
        assertEquals(
            SignOutResult.Message(
                "You are signed in with the CS_ACCESS_TOKEN environment variable. " +
                    "Unset it and restart the IDE to sign out.",
            ),
            signOutResult(true, status("env-token-override")),
        )
    }

    @Test
    fun `sign out while signed out says not signed in`() {
        assertEquals(SignOutResult.Message("Not signed in to CodeScene."), signOutResult(true, status("signed-out")))
    }

    @Test
    fun `sign out without a status says not signed in`() {
        assertEquals(SignOutResult.Message(NOT_SIGNED_IN_MESSAGE), signOutResult(true, null))
    }

    @Test
    fun `sign out while inactive shows the inactive message`() {
        assertEquals(SignOutResult.Message(INACTIVE_MESSAGE), signOutResult(false, status("signed-in")))
        assertEquals(SignOutResult.Message(INACTIVE_MESSAGE), signOutResult(false, null))
    }

    @Test
    fun `sign in action is visible only when active`() {
        assertTrue(isSignInActionVisible(true))
        assertFalse(isSignInActionVisible(false))
    }

    @Test
    fun `reauthorize is visible when active and reauthorize is needed`() {
        assertTrue(isReauthorizeVisible(true, status("signed-in-reauthorize-needed")))
    }

    @Test
    fun `reauthorize is hidden when inactive, not needed or without status`() {
        assertFalse(isReauthorizeVisible(false, status("signed-in-reauthorize-needed")))
        assertFalse(isReauthorizeVisible(true, status("signed-in")))
        assertFalse(isReauthorizeVisible(true, null))
    }

    @Test
    fun `sign in action when signed in shows the surface without starting sign in`() {
        assertEquals(Pair(true, false), signInActionBehavior(true, status("signed-in")))
    }

    @Test
    fun `sign in action when signed out shows the surface and starts sign in`() {
        assertEquals(Pair(true, true), signInActionBehavior(true, status("signed-out")))
    }

    @Test
    fun `sign in action while inactive does nothing`() {
        assertEquals(Pair(false, false), signInActionBehavior(false, status("signed-out")))
    }

    @Test
    fun `sign in action while signing in starts sign in`() {
        assertEquals(Pair(true, true), signInActionBehavior(true, status("signing-in")))
    }
}
