package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings

data class AuthSettingsSnapshot(
    val signInEnabled: Boolean,
    val serverUrl: String,
    val accessToken: String,
)

fun blankToNull(value: String): String? {
    val trimmed = value.trim()
    return if (trimmed.isEmpty()) null else trimmed
}

fun authConfiguration(snapshot: AuthSettingsSnapshot): Pair<String?, String?> {
    val serverUrl = blankToNull(snapshot.serverUrl)
    val token = blankToNull(snapshot.accessToken)
    return Pair(serverUrl, token)
}

fun isAuthSettingsChange(
    old: CodeSceneGlobalSettings,
    new: CodeSceneGlobalSettings,
    tokenChanged: Boolean,
): Boolean {
    return old.signInEnabled != new.signInEnabled ||
        old.signInServerUrl != new.signInServerUrl ||
        old.authTokenConfigured != new.authTokenConfigured ||
        tokenChanged
}
