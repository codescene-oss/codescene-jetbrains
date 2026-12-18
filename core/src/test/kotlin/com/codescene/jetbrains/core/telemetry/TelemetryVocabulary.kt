package com.codescene.jetbrains.core.telemetry

object TelemetryVocabulary {
    val SENDABLE: Set<String> =
        setOf(
            "session-started",
            "session-ended",
            "auth-sign-in-started",
            "auth-sign-in-completed",
            "auth-sign-in-cancelled",
            "auth-sign-in-failed",
            "auth-reauthorize-started",
            "auth-reauthorize-failed",
            "auth-sign-out",
            "auth-pat-set",
            "auth-pat-removed",
            "docs-open-interactive-panel",
            "code-health-monitor-open-settings",
            "code-health-monitor-open-link",
            "code-health-monitor-visibility",
            "ai-prompt-sent-to-chat",
            "ai-prompt-copied",
            "ai-prompt-failed",
        )

    val ALL: Set<String> get() = SENDABLE
}
