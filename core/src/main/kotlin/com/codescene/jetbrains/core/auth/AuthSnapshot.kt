package com.codescene.jetbrains.core.auth

import com.fasterxml.jackson.databind.JsonNode

data class AuthSnapshot(
    val active: Boolean,
    val status: JsonNode?,
    val accounts: JsonNode?,
    val projects: JsonNode?,
    val repo: AuthRepoRef?,
    val linkedProject: JsonNode?,
    val projectSource: String?,
    val projectReason: String?,
    val projectCandidates: JsonNode,
    val surface: AuthSurface,
    val step: String,
    val context: String,
    val syncing: Boolean,
    val signInBannerHidden: Boolean,
)

val INACTIVE_SNAPSHOT =
    AuthSnapshot(
        active = false,
        status = null,
        accounts = null,
        projects = null,
        repo = null,
        linkedProject = null,
        projectSource = null,
        projectReason = null,
        projectCandidates =
            com.codescene.jetbrains.core.cli.RpcJson.mapper
                .createArrayNode(),
        surface = AuthSurface.MONITOR,
        step = "summary",
        context = "manual",
        syncing = false,
        signInBannerHidden = false,
    )
