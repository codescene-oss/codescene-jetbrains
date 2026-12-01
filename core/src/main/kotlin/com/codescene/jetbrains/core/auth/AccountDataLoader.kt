package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contracts.ILogger
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.future.await

class AccountDataLoader(
    private val client: AuthClient,
    private val logger: ILogger,
    private val scope: CoroutineScope,
) {
    private var accountLoadSeq: Long = 0
    private var loadedKey: String? = null
    private var accountsData: JsonNode? = null
    private var projectsData: JsonNode? = null
    private var loadingDeferred: CompletableDeferred<Unit>? = null

    var accountLoading: Boolean = false
        private set

    fun accounts(): JsonNode? = accountsData

    fun projects(): JsonNode? = projectsData

    suspend fun load(
        key: String?,
        force: Boolean = false,
    ): Boolean {
        if (!force && key == loadedKey) {
            return false
        }

        val seq = ++accountLoadSeq
        loadedKey = key

        if (key == null) {
            val hadData = accountsData != null || projectsData != null
            accountsData = null
            projectsData = null
            return hadData
        }

        accountLoading = true
        val deferred = CompletableDeferred<Unit>()
        loadingDeferred = deferred

        try {
            val accountsAsync = requestAsync { client.listAccounts() }
            val projectsAsync = requestAsync { client.listProjects() }

            val accounts = accountsAsync.await()
            val projects = projectsAsync.await()

            if (seq == accountLoadSeq) {
                accountsData = accounts
                projectsData = projects
            }
        } finally {
            if (seq == accountLoadSeq) {
                accountLoading = false
                deferred.complete(Unit)
            } else {
                deferred.cancel()
            }
        }
        return true
    }

    private fun requestAsync(request: () -> CompletableFuture<JsonNode>): Deferred<JsonNode?> =
        scope.async {
            try {
                request().await()
            } catch (e: Exception) {
                val code = authErrorCode(e) ?: "unknown"
                logger.warn("[auth] account data request failed code=$code")
                null
            }
        }

    suspend fun settled() {
        while (true) {
            val current = loadingDeferred
            if (current == null || !accountLoading) {
                return
            }
            current.await()
            if (!accountLoading) {
                return
            }
        }
    }
}
