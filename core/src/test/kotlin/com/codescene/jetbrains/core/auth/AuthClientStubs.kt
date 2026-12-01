package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture

internal fun stubbedAuthClient(bundle: ContractBundle = ContractBundle.default): AuthClient {
    fun done(
        entity: String,
        variant: String,
    ): CompletableFuture<JsonNode> = CompletableFuture.completedFuture(bundle.fixture(entity, variant))

    return mockk(relaxed = true) {
        every { configure(any(), any()) } answers { done("auth-status", "signed-in") }
        every { status() } answers { done("auth-status", "signed-in") }
        every { login() } answers { done("auth-status", "signing-in") }
        every { reauthorize() } answers { done("auth-status", "signing-in") }
        every { logout() } answers { done("auth-status", "signed-out") }
        every { cancelLogin(any()) } answers { done("auth-status", "signed-out") }
        every { selectAccount(any()) } answers { done("auth-status", "signed-in") }
        every { syncAccount(any()) } answers { done("auth-status", "signed-in") }
        every { listAccounts() } answers { done("account-list", "minimal") }
        every { listProjects() } answers { done("project-list", "minimal") }
        every { getProjectLink(any()) } answers { done("project-link", "minimal") }
        every { setProjectLink(any(), any()) } answers { done("project-link", "minimal") }
    }
}
