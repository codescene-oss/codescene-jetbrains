package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.node.ObjectNode

private const val CODESCENE_STACK_PREFIX = "com.codescene."

fun isOriginatingFromCodescene(throwable: Throwable): Boolean {
    val frame = throwable.stackTrace.firstOrNull() ?: return false
    return frame.className.startsWith(CODESCENE_STACK_PREFIX)
}

fun telemetryErrorParams(
    throwable: Throwable,
    context: String? = null,
    repositoryPaths: List<String> = emptyList(),
): ObjectNode =
    RpcJson.objectNode().apply {
        put("name", throwable::class.java.name)
        throwable.message?.let { put("message", it) }
        put("stack", throwable.stackTraceToString())
        context?.let { put("context", it) }
        val paths = repositoryPaths.filter { it.isNotBlank() }.distinct()
        if (paths.isNotEmpty()) putArray("repository-paths").apply { paths.forEach(::add) }
    }
