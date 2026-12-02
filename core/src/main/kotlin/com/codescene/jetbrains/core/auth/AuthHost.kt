package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contracts.ILogger

interface AuthHost {
    fun readSettings(): AuthSettingsSnapshot

    fun capabilities(): Set<String>

    fun ensureSession()

    fun restartServer()

    fun openExternal(url: String)

    fun logUsage(
        name: String,
        data: Map<String, Any>,
    )

    val logger: ILogger
}

interface AuthProjectHost {
    fun openExternal(url: String)

    fun openServerSettings()

    fun writeAccessToken(token: String?): Boolean

    fun logUsage(
        name: String,
        data: Map<String, Any>,
    )

    suspend fun logUsageDelivered(
        name: String,
        data: Map<String, Any>,
    )
}
