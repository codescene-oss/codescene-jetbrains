package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.util.concurrent.CompletableFuture

abstract class ObjectivesServiceFixture {
    protected val jackson = ContractBundle.mapper
    protected val requests = mutableListOf<Pair<JsonNode, CompletableFuture<JsonNode>>>()
    protected var capabilities = setOf("objectives-v1")
    protected var notifications = 0

    protected val client =
        ObjectivesClient(
            CsIdeTransport { _, params ->
                CompletableFuture<JsonNode>().also { requests.add(params to it) }
            },
        )

    protected fun service(windows: Boolean = false): ObjectivesService =
        ObjectivesService(client, { capabilities }, TestLogger, windows).also { service ->
            service.addListener { notifications++ }
        }

    protected fun snapshot(
        repoRoot: String = REPO,
        variant: String = "full",
    ): ObjectNode =
        (ContractBundle.default.fixture("objectives-snapshot", variant).deepCopy<JsonNode>() as ObjectNode)
            .put("repo-root", repoRoot)

    protected fun context(
        repoPath: String? = REPO,
        settled: Boolean = true,
        active: Boolean = true,
        signedIn: Boolean = true,
    ) = ObjectivesContext(
        active = active,
        settled = settled,
        signedIn = signedIn,
        repoPath = repoPath,
        reauthorizable = false,
    )

    protected fun signedOut() = context(settled = false, signedIn = false)

    protected fun started(service: ObjectivesService = service()): ObjectivesService =
        service.also { it.onSessionStarted() }

    protected companion object {
        const val REPO = "/work/fake-repo"
    }
}
