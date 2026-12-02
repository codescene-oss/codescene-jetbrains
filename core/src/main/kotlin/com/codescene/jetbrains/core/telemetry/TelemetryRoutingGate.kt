package com.codescene.jetbrains.core.telemetry

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val TELEMETRY_HOLD_BOUND_MS = 15_000L

const val TELEMETRY_MAX_HELD = 100

class TelemetryRoutingGate<T>(
    private val timerScope: CoroutineScope,
    private val send: (T) -> Unit,
    private val isFirst: (T) -> Boolean = { false },
    private val boundMs: Long = TELEMETRY_HOLD_BOUND_MS,
    private val maxHeld: Int = TELEMETRY_MAX_HELD,
) {
    private val queue = ArrayList<T>()
    private var generation = 0
    private var held = false
    private var closed = false
    private var boundJob: Job? = null

    /** Holds events. With [armBound] false, the time bound only starts at [armBound]. */
    @Synchronized
    fun hold(armBound: Boolean = true): Int {
        if (closed) return generation
        generation++
        held = true
        if (armBound) armBound()
        return generation
    }

    /** Starts the time bound of the current hold, unless it is already running. */
    @Synchronized
    fun armBound() {
        if (!held || boundJob != null) return
        boundJob = timerScope.launch { releaseAfter(boundMs) }
    }

    @Synchronized
    fun ready(generation: Int) {
        if (generation == this.generation && held) release()
    }

    @Synchronized
    fun submit(item: T) {
        if (!held) {
            send(item)
            return
        }
        queue.add(item)
        if (queue.size > maxHeld) dropOldest()
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        release()
    }

    private suspend fun releaseAfter(delayMs: Long) {
        delay(delayMs)
        synchronized(this) { if (held) release() }
    }

    private fun dropOldest() {
        val index = queue.indexOfFirst { !isFirst(it) }
        if (index >= 0) queue.removeAt(index)
    }

    private fun release() {
        held = false
        boundJob?.cancel()
        boundJob = null
        val items = queue.filter(isFirst) + queue.filterNot(isFirst)
        queue.clear()
        items.forEach(send)
    }
}
