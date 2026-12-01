package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.JsonRpcException
import java.util.concurrent.ExecutionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorsTest {
    @Test
    fun `authErrorCode returns the code through an ExecutionException wrapper`() {
        val wrapped = ExecutionException(JsonRpcException(-32803, "Sign-in failed", null, "auth/network"))

        assertEquals("auth/network", authErrorCode(wrapped))
    }

    @Test
    fun `authErrorCode returns null for a non-auth dataCode`() {
        val error = JsonRpcException(-32603, "Internal error", null, "some-other-code")

        assertNull(authErrorCode(error))
    }

    @Test
    fun `authErrorCode returns null for a plain exception`() {
        val error = IllegalStateException("Something went wrong")

        assertNull(authErrorCode(error))
    }

    @Test
    fun `authErrorCode returns null for a null dataCode`() {
        val error = JsonRpcException(-32603, "Internal error", null, null)

        assertNull(authErrorCode(error))
    }

    @Test
    fun `authErrorCode returns code starting with auth slash`() {
        val error = JsonRpcException(-32803, "Auth error", null, "auth/cancelled")

        assertEquals("auth/cancelled", authErrorCode(error))
    }

    @Test
    fun `isMethodNotFound is true for rpcCode -32601`() {
        val error = JsonRpcException(-32601, "Method not found", null, null)

        assertTrue(isMethodNotFound(error))
    }

    @Test
    fun `isMethodNotFound is false for other rpcCodes`() {
        val error = JsonRpcException(-32603, "Internal error", null, null)

        assertFalse(isMethodNotFound(error))
    }

    @Test
    fun `isMethodNotFound is false for non-JsonRpcException`() {
        val error = IllegalStateException("Something went wrong")

        assertFalse(isMethodNotFound(error))
    }

    @Test
    fun `isMethodNotFound works through ExecutionException wrapper`() {
        val wrapped = ExecutionException(JsonRpcException(-32601, "Method not found", null, null))

        assertTrue(isMethodNotFound(wrapped))
    }

    @Test
    fun `authFailureLog prints unknown when there is no code`() {
        val error = JsonRpcException(-32603, "Internal error", null, null)

        assertEquals("[auth] auth-sign-in failed code=unknown", authFailureLog("auth-sign-in", error))
    }

    @Test
    fun `authFailureLog prints the auth error code`() {
        val error = JsonRpcException(-32803, "Sign-in failed", null, "auth/network")

        assertEquals("[auth] auth-sign-in failed code=auth/network", authFailureLog("auth-sign-in", error))
    }

    @Test
    fun `authFailureLog prints unknown for non-auth error codes`() {
        val error = JsonRpcException(-32603, "Internal error", null, "some-other-code")

        assertEquals("[auth] auth-logout failed code=unknown", authFailureLog("auth-logout", error))
    }

    @Test
    fun `authFailureLog works with different message types`() {
        val error = JsonRpcException(-32803, "Failed", null, "auth/timeout")

        assertEquals("[auth] auth-reauthorize failed code=auth/timeout", authFailureLog("auth-reauthorize", error))
    }
}
