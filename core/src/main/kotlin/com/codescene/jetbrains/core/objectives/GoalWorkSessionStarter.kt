package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.contracts.ILogger
import java.util.concurrent.CompletableFuture

enum class WorkSessionAction(
    val label: String,
) {
    REAUTHORIZE("Re-authorize"),
    SIGN_IN("Sign in"),
}

data class WorkSessionNotice(
    val message: String,
    val action: WorkSessionAction? = null,
)

class GoalWorkSessionStarter(
    private val service: ObjectivesService,
    private val client: ObjectivesClient,
    private val logger: ILogger,
) {
    fun start(goalId: Long): CompletableFuture<WorkSessionNotice?> {
        if (!service.workSessionsCapable) {
            logger.info("[goal-work-sessions] Ignoring work session start: capability not present")
            return CompletableFuture.completedFuture(null)
        }
        val repoRoot = service.findSnapshotWithGoal(goalId)?.path("repo-root")?.asText(null)
        if (repoRoot == null) {
            logger.info("[goal-work-sessions] Goal $goalId not found in any snapshot")
            return CompletableFuture.completedFuture(null)
        }
        val started =
            try {
                client.startWorkSession(repoRoot, goalId)
            } catch (e: Exception) {
                CompletableFuture.failedFuture(e)
            }
        return started.handle { result, error ->
            if (error != null) {
                logger.warn("[goal-work-sessions] start failed: ${error.message}")
                WorkSessionNotice(NETWORK)
            } else {
                notice(result)
            }
        }
    }

    private fun notice(result: WorkSessionStartResult): WorkSessionNotice? =
        when (result) {
            WorkSessionStartResult.STARTED, WorkSessionStartResult.UNAVAILABLE -> {
                null
            }

            WorkSessionStartResult.GOAL_INACTIVE -> {
                WorkSessionNotice("This Goal is no longer active, so a work session can't be started.")
            }

            WorkSessionStartResult.PARENT_INACTIVE -> {
                WorkSessionNotice("This Goal's Policy is inactive, so a work session can't be started.")
            }

            WorkSessionStartResult.NETWORK -> {
                WorkSessionNotice(NETWORK)
            }

            WorkSessionStartResult.SCOPE_MISSING -> {
                if (service.context.reauthorizable) {
                    WorkSessionNotice("Re-authorize CodeScene to use work sessions.", WorkSessionAction.REAUTHORIZE)
                } else {
                    WorkSessionNotice("Your access token doesn't allow work sessions.")
                }
            }

            WorkSessionStartResult.SIGNED_OUT -> {
                WorkSessionNotice("Sign in to CodeScene to use work sessions.", WorkSessionAction.SIGN_IN)
            }
        }

    private companion object {
        const val NETWORK = "Couldn't reach CodeScene to start the work session. Try again."
    }
}
