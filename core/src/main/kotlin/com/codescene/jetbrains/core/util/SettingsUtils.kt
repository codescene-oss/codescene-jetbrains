package com.codescene.jetbrains.core.util

fun isAuthTokenConfigured(token: String): Boolean = token.isNotEmpty() && token.isNotBlank()

// The webview declares no flag this plugin enables (cs-webview 2.5.25 removed ace-status-indicator).
fun resolveFeatureFlags(): List<String> = emptyList()
