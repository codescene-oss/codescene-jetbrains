package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture

object ObjectivesNotices {
    const val CHANGED = "cs-ide/objectivesChanged"
}

enum class WorkSessionStartResult(
    val wire: String,
) {
    STARTED("started"),
    GOAL_INACTIVE("goal-inactive"),
    PARENT_INACTIVE("parent-inactive"),
    SCOPE_MISSING("scope-missing"),
    SIGNED_OUT("signed-out"),
    NETWORK("network"),
    UNAVAILABLE("unavailable"),
    ;

    companion object {
        fun fromWire(value: String?): WorkSessionStartResult = entries.firstOrNull { it.wire == value } ?: UNAVAILABLE
    }
}

class ObjectivesClient(
    private val transport: CsIdeTransport,
) {
    fun snapshot(repoPath: String): CompletableFuture<JsonNode> {
        val params = RpcJson.objectNode().put("repo-path", repoPath)
        return transport.request("cs-ide/objectives", params)
    }

    fun startWorkSession(
        repoPath: String,
        goalId: Long,
    ): CompletableFuture<WorkSessionStartResult> {
        val params = RpcJson.objectNode().put("repo-path", repoPath).put("goal-id", goalId)
        return transport
            .request("cs-ide/goalWorkSessionStart", params)
            .thenApply { WorkSessionStartResult.fromWire(RpcJson.text(it, "result")) }
    }
}
