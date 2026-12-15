package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.isSignedIn
import com.codescene.jetbrains.core.auth.reauthorizeNeeded
import com.fasterxml.jackson.databind.JsonNode

data class ObjectivesContext(
    val active: Boolean,
    val settled: Boolean,
    val signedIn: Boolean,
    val repoPath: String?,
    val reauthorizable: Boolean,
)

val NO_CONTEXT =
    ObjectivesContext(active = false, settled = false, signedIn = false, repoPath = null, reauthorizable = false)

fun objectivesContext(snapshot: AuthSnapshot): ObjectivesContext =
    ObjectivesContext(
        active = snapshot.active,
        settled = isSignedIn(snapshot.status) && !snapshot.syncing,
        signedIn = isSignedIn(snapshot.status),
        repoPath = snapshot.repo?.path,
        reauthorizable = snapshot.active && reauthorizeNeeded(snapshot.status),
    )

data class CwfObjectives(
    val snapshot: JsonNode?,
    val loading: Boolean,
    val workSessions: Boolean,
)

val NO_OBJECTIVES = CwfObjectives(snapshot = null, loading = false, workSessions = false)
