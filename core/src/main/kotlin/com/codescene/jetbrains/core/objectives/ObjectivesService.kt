package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.contracts.ILogger
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CopyOnWriteArrayList

const val OBJECTIVES_CAPABILITY = "objectives-v1"
const val GOAL_WORK_SESSIONS_CAPABILITY = "goal-work-sessions-v1"

class ObjectivesService(
    private val client: ObjectivesClient,
    private val capabilities: () -> Set<String>,
    private val logger: ILogger,
    private val windows: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows"),
) {
    private data class Request(
        val repoPath: String,
        val key: String,
        val epoch: Long,
    )

    private val lock = Any()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val snapshots = LinkedHashMap<String, JsonNode>()
    private val pending = HashMap<String, Int>()
    private var capable = false
    private var workSessions = false
    private var epoch = 0L
    private var hasSettled = false
    private var current = NO_CONTEXT
    private var published = NO_OBJECTIVES

    val workSessionsCapable: Boolean get() = synchronized(lock) { workSessions }

    val context: ObjectivesContext get() = synchronized(lock) { current }

    fun addListener(listener: () -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    fun onSessionStarted() {
        val caps = capabilities()
        val request =
            synchronized(lock) {
                capable = OBJECTIVES_CAPABILITY in caps
                workSessions = GOAL_WORK_SESSIONS_CAPABILITY in caps
                epoch++
                hasSettled = current.settled
                snapshots.clear()
                begin()
            }
        request?.let(::send)
        publish()
    }

    fun setContext(next: ObjectivesContext) {
        val request =
            synchronized(lock) {
                val load = needsLoad(current, next)
                if (current.signedIn && !next.signedIn) dropSession()
                current = next
                hasSettled = hasSettled || next.settled
                if (load) begin() else null
            }
        request?.let(::send)
        publish()
    }

    fun onNotification(
        method: String,
        params: JsonNode,
    ) {
        if (method != ObjectivesNotices.CHANGED) return
        synchronized(lock) { store(params) }
        publish()
    }

    fun view(): CwfObjectives = synchronized(lock) { currentView() }

    fun findSnapshotWithGoal(goalId: Long): JsonNode? =
        synchronized(lock) {
            val shown = servableRepo()?.let { snapshots[normalize(it)] }
            (listOfNotNull(shown) + snapshots.values).firstOrNull { containsGoal(it, goalId) }
        }

    private fun dropSession() {
        epoch++
        hasSettled = false
        snapshots.clear()
    }

    private fun needsLoad(
        previous: ObjectivesContext,
        next: ObjectivesContext,
    ): Boolean {
        val repoPath = next.repoPath ?: return false
        if (!next.settled) return false
        val previousRepo = previous.repoPath ?: return true
        return !previous.settled || !previous.active || normalize(previousRepo) != normalize(repoPath)
    }

    private fun begin(): Request? {
        val repoPath = current.repoPath?.takeIf { current.active && capable && current.settled } ?: return null
        val key = normalize(repoPath)
        pending[key] = (pending[key] ?: 0) + 1
        return Request(repoPath, key, epoch)
    }

    private fun send(request: Request) {
        val future =
            try {
                client.snapshot(request.repoPath)
            } catch (e: Exception) {
                finish(request, null, e)
                return
            }
        future.whenComplete { snapshot, error -> finish(request, snapshot, error) }
    }

    private fun finish(
        request: Request,
        snapshot: JsonNode?,
        error: Throwable?,
    ) {
        synchronized(lock) {
            if (error != null) {
                logger.warn("[objectives] request failed: ${error.message}")
            } else if (snapshot != null) {
                logger.debug(
                    "[objectives] requested snapshot repo=${request.repoPath} " +
                        "state=${snapshot.path("state").asText()} count=${snapshot.path("objectives").size()}",
                )
                if (request.epoch == epoch) store(snapshot)
            }
            val remaining = (pending[request.key] ?: 1) - 1
            if (remaining > 0) pending[request.key] = remaining else pending.remove(request.key)
        }
        publish()
    }

    private fun store(snapshot: JsonNode) {
        if (!current.signedIn) return
        val root = snapshot.path("repo-root").asText(null) ?: return
        snapshots[normalize(root)] = snapshot
    }

    private fun currentView(): CwfObjectives {
        val key = servableRepo()?.let(::normalize)
        return CwfObjectives(
            snapshot = key?.let { snapshots[it] },
            loading = key != null && key in pending,
            workSessions = workSessions,
        )
    }

    private fun servableRepo(): String? = current.repoPath?.takeIf { current.active && capable && hasSettled }

    private fun containsGoal(
        snapshot: JsonNode,
        goalId: Long,
    ): Boolean =
        snapshot.path("objectives").any { objective ->
            objective.path("kind").asText() == "goal" && objective.path("id").asLong() == goalId
        }

    private fun normalize(path: String): String {
        val unified = path.replace('\\', '/').trimEnd('/')
        return if (windows) unified.lowercase() else unified
    }

    private fun publish() {
        val changed =
            synchronized(lock) {
                val next = currentView()
                if (next == published) {
                    false
                } else {
                    published = next
                    true
                }
            }
        if (changed) listeners.forEach { it() }
    }
}
