package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.net.URI

fun state(status: JsonNode?): String? {
    if (status == null) return null
    return RpcJson.text(status, "state")
}

fun credentialSource(status: JsonNode?): String? {
    if (status == null) return null
    return RpcJson.text(status, "credentialSource", "credential-source")
}

fun isSignedIn(status: JsonNode?): Boolean = state(status) == "signed-in"

fun envTokenPresent(status: JsonNode?): Boolean = status?.get("env-token-present")?.asBoolean() == true

fun oauthSupported(status: JsonNode?): Boolean? {
    val field = status?.get("oauth-supported") ?: return null
    if (field.isNull) return null
    return field.asBoolean()
}

fun reauthorizeNeeded(status: JsonNode?): Boolean = status?.get("reauthorize-needed")?.asBoolean() == true

fun userId(status: JsonNode?): String? {
    if (status == null) return null
    val user = RpcJson.field(status, "user") ?: return null
    return RpcJson.text(user, "id")
}

fun loginId(status: JsonNode?): String? {
    if (status == null) return null
    val login = RpcJson.field(status, "login") ?: return null
    if (login.isNull) return null
    return RpcJson.text(login, "loginId", "login-id")
}

fun authorizeUrl(status: JsonNode?): String? {
    if (status == null) return null
    val login = RpcJson.field(status, "login") ?: return null
    if (login.isNull) return null
    return RpcJson.text(login, "authorizeUrl", "authorize-url")
}

fun pendingLoginId(pending: JsonNode?): String? = pending?.let { RpcJson.text(it, "loginId", "login-id") }

fun pendingAuthorizeUrl(pending: JsonNode?): String? =
    pending?.let {
        RpcJson.text(it, "authorizeUrl", "authorize-url")
    }

fun patUrl(status: JsonNode?): String? {
    if (status == null) return null
    val server = RpcJson.field(status, "server") ?: return null
    return RpcJson.text(server, "patUrl", "pat-url")
}

fun errorCode(status: JsonNode?): String? {
    if (status == null) return null
    val error = RpcJson.field(status, "error") ?: return null
    if (error.isNull) return null
    return RpcJson.text(error, "code")
}

fun accountDataKey(status: JsonNode?): String? {
    if (status == null || !isSignedIn(status)) return null
    return listOf(
        nestedText(status, "server", "url"),
        credentialSource(status),
        nestedText(status, "user", "id"),
        nestedText(status, "account", "id"),
    ).joinToString("|") { it.orEmpty() }
}

private fun nestedText(
    status: JsonNode,
    field: String,
    key: String,
): String? = RpcJson.field(status, field)?.let { RpcJson.text(it, key) }

fun webviewStatus(status: JsonNode?): ObjectNode {
    if (status == null || status.isNull) return RpcJson.objectNode()
    val copy = status.deepCopy<ObjectNode>()
    copy.remove("ace-credential")
    return copy
}

fun isOpenableUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        (scheme == "http" || scheme == "https") && uri.host != null
    } catch (e: Exception) {
        false
    }
}
