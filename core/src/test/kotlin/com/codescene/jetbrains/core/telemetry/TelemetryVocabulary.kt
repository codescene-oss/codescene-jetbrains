package com.codescene.jetbrains.core.telemetry

object TelemetryVocabulary {
    val ACE_GATED: Set<String> = setOf(
        "ace_info/presented",
        "ace_info/acknowledged",
        "refactor/requested",
        "refactor/presented",
        "refactor/applied",
        "refactor/rejected",
        "refactor/diff_shown",
        "refactor/copy_code"
    )

    val SENDABLE: Set<String> = setOf(
        "on_activate_extension",
        "on_activate_extension_error",
        "unhandled_error",
        "session/started",
        "session/ended",
        "open_code_health_docs",
        "open_interactive_docs_panel",
        "control_center/visibility",
        "control_center/open-settings",
        "control_center/open-link",
        "code_health_monitor/visibility",
        "code_health_monitor/file_added",
        "code_health_monitor/file_updated",
        "code_health_monitor/file_removed",
        "code_health_details/visibility",
        "review_or_delta_timeout",
        "analysis/performance",
        "auth/sign-in-started",
        "auth/sign-in-completed",
        "auth/sign-in-cancelled",
        "auth/sign-in-failed",
        "auth/reauthorize-started",
        "auth/reauthorize-failed",
        "auth/sign-out",
        "auth/pat-set",
        "auth/pat-removed",
        "stats"
    )

    val ALL: Set<String> get() = SENDABLE + ACE_GATED
}
