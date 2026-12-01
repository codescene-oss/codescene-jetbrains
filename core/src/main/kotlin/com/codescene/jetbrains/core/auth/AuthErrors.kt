package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.CsIdeErrors
import com.codescene.jetbrains.core.cli.JsonRpcException

fun authErrorCode(error: Throwable): String? {
    val unwrapped = CsIdeErrors.unwrap(error)
    if (unwrapped !is JsonRpcException) return null
    val dataCode = unwrapped.dataCode ?: return null
    return if (dataCode.startsWith("auth/")) dataCode else null
}

fun isMethodNotFound(error: Throwable): Boolean {
    val unwrapped = CsIdeErrors.unwrap(error)
    return unwrapped is JsonRpcException && unwrapped.rpcCode == -32601
}

fun authFailureLog(
    messageType: String,
    error: Throwable,
): String {
    val code = authErrorCode(error) ?: "unknown"
    return "[auth] $messageType failed code=$code"
}
