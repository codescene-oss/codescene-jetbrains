package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthState
import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.isSignedIn
import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.JsonNode

internal object AuthStatusFixtures {
    private fun status(
        state: String,
        credentialSource: String?,
        reauthorizeNeeded: Boolean = false,
        envTokenPresent: Boolean = false,
        oauthSupported: Boolean? = null,
        error: String? = null,
    ): JsonNode =
        RpcJson.mapper.readTree(
            """
            {
              "state": "$state",
              "credential-source": ${credentialSource?.let { "\"$it\"" } ?: "null"},
              "env-token-present": $envTokenPresent,
              "server": {"url": "https://cloud.example.invalid", "onprem": false, "source": "default"},
              "oauth-supported": $oauthSupported,
              "reauthorize-needed": $reauthorizeNeeded,
              "login": null,
              "error": ${error?.let { """{"code": "$it", "message": "failed"}""" } ?: "null"}
            }
            """.trimIndent(),
        )

    val signedOut: JsonNode = status("signed-out", null)
    val signedInOauth: JsonNode = status("signed-in", "oauth", oauthSupported = true)
    val signedInSettingToken: JsonNode = status("signed-in", "setting-token")
    val signedInEnvToken: JsonNode = status("signed-in", "env-token", envTokenPresent = true)
    val reauthorizeNeeded: JsonNode = status("signed-in", "oauth", reauthorizeNeeded = true, oauthSupported = true)
    val signedOutEnvToken: JsonNode = status("signed-out", null, envTokenPresent = true, error = "auth/invalid-token")
    val signedOutOauthUnsupported: JsonNode = status("signed-out", null, oauthSupported = false)
    val signedOutNetworkError: JsonNode = status("signed-out", null, error = "auth/network")
    val signedOutInvalidToken: JsonNode = status("signed-out", null, error = "auth/invalid-token")

    val inactive: AppAuthState = appState(active = false, status = null)

    fun appState(
        active: Boolean,
        status: JsonNode?,
    ): AppAuthState =
        AppAuthState(
            active = active,
            capabilities = if (active) setOf("auth-v1") else emptySet(),
            status = status,
            signedIn = isSignedIn(status),
            accounts = null,
            projects = null,
            accountDataKey = null,
        )

    fun activeSnapshot(status: JsonNode?): AuthSnapshot = INACTIVE_SNAPSHOT.copy(active = true, status = status)
}
