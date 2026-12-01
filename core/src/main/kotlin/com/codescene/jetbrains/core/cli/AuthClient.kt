package com.codescene.jetbrains.core.cli

import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture

object AuthNotices {
    const val STATUS_CHANGED = "cs-ide/authStatusChanged"

    fun status(
        method: String,
        params: JsonNode,
    ): JsonNode? = if (method == STATUS_CHANGED) params else null
}

class AuthClient(
    private val transport: CsIdeTransport,
) {
    fun configure(
        serverUrl: String?,
        accessToken: String?,
    ): CompletableFuture<JsonNode> {
        val params =
            RpcJson.objectNode().apply {
                set<JsonNode>("server-url", serverUrl?.let { RpcJson.mapper.valueToTree(it) } ?: nullNode())
                set<JsonNode>("access-token", accessToken?.let { RpcJson.mapper.valueToTree(it) } ?: nullNode())
            }
        return transport.request("cs-ide/auth-configure", params)
    }

    fun status(): CompletableFuture<JsonNode> = transport.request("cs-ide/auth-status", RpcJson.objectNode())

    fun login(): CompletableFuture<JsonNode> = transport.request("cs-ide/auth-login", RpcJson.objectNode())

    fun reauthorize(): CompletableFuture<JsonNode> = transport.request("cs-ide/auth-reauthorize", RpcJson.objectNode())

    fun logout(): CompletableFuture<JsonNode> = transport.request("cs-ide/auth-logout", RpcJson.objectNode())

    fun listAccounts(): CompletableFuture<JsonNode> =
        transport.request("cs-ide/auth-list-accounts", RpcJson.objectNode())

    fun listProjects(): CompletableFuture<JsonNode> = transport.request("cs-ide/projects-list", RpcJson.objectNode())

    fun cancelLogin(loginId: String): CompletableFuture<JsonNode> {
        val params = RpcJson.objectNode().put("login-id", loginId)
        return transport.request("cs-ide/auth-cancel-login", params)
    }

    fun selectAccount(accountId: String): CompletableFuture<JsonNode> {
        val params = RpcJson.objectNode().put("account-id", accountId)
        return transport.request("cs-ide/auth-select-account", params)
    }

    fun syncAccount(repoPath: String): CompletableFuture<JsonNode> {
        val params = RpcJson.objectNode().put("repo-path", repoPath)
        return transport.request("cs-ide/auth-sync-account", params)
    }

    fun getProjectLink(repoPath: String): CompletableFuture<JsonNode> {
        val params = RpcJson.objectNode().put("repo-path", repoPath)
        return transport.request("cs-ide/project-link-get", params)
    }

    fun setProjectLink(
        repoPath: String,
        projectId: String?,
    ): CompletableFuture<JsonNode> {
        val params =
            RpcJson.objectNode().apply {
                put("repo-path", repoPath)
                set<JsonNode>("project-id", projectId?.let { RpcJson.mapper.valueToTree(it) } ?: nullNode())
            }
        return transport.request("cs-ide/project-link-set", params)
    }
}
