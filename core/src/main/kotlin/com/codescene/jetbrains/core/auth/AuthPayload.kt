package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.node.ObjectNode

const val IDE_AUTH_FLAG = "ide-auth"

fun authPayload(snapshot: AuthSnapshot): ObjectNode? {
    if (!snapshot.active || snapshot.status == null) return null

    val payload = RpcJson.objectNode()
    payload.set<ObjectNode>("status", webviewStatus(snapshot.status))
    payload.set<ObjectNode>("accounts", snapshot.accounts)
    payload.set<ObjectNode>("projects", snapshot.projects)

    if (snapshot.repo != null) {
        val repoNode = RpcJson.objectNode()
        repoNode.put("path", snapshot.repo.path)
        repoNode.put("name", snapshot.repo.name)
        payload.set<ObjectNode>("repo", repoNode)
    } else {
        payload.putNull("repo")
    }

    payload.set<ObjectNode>("linked-project", snapshot.linkedProject)

    return payload
}

fun authFlowPayload(snapshot: AuthSnapshot): ObjectNode? {
    if (!snapshot.active) return null

    val payload = RpcJson.objectNode()
    payload.put("step", snapshot.step)
    payload.put("context", snapshot.context)
    payload.set<ObjectNode>("project-source", snapshot.projectSource?.let { RpcJson.mapper.valueToTree(it) })
    payload.put("syncing", snapshot.syncing)
    payload.set<ObjectNode>("project-reason", snapshot.projectReason?.let { RpcJson.mapper.valueToTree(it) })
    payload.set<ObjectNode>("project-candidates", snapshot.projectCandidates)

    return payload
}
