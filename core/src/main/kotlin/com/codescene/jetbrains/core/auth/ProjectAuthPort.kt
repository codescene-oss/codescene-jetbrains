package com.codescene.jetbrains.core.auth

import com.fasterxml.jackson.databind.JsonNode

interface ProjectAuthPort {
    fun onAppStateChanged()

    fun armSignInSync()

    fun repo(): AuthRepoRef?

    suspend fun loadLinkFor(key: String)
}

data class AppAuthState(
    val active: Boolean,
    val capabilities: Set<String>,
    val status: JsonNode?,
    val signedIn: Boolean,
    val accounts: JsonNode?,
    val projects: JsonNode?,
    val accountDataKey: String?,
)
