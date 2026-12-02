package com.codescene.jetbrains.core.util

object TelemetryEvents {
    const val ON_ACTIVATE_EXTENSION = "on_activate_extension"
    const val ON_ACTIVATE_EXTENSION_ERROR = "on_activate_extension_error"
    const val UNHANDLED_ERROR = "unhandled_error"

    const val SESSION_STARTED = "session/started"
    const val SESSION_ENDED = "session/ended"

    const val OPEN_CODE_HEALTH_DOCS = "open_code_health_docs"
    const val OPEN_DOCS_PANEL = "open_interactive_docs_panel"

    const val SETTINGS_VISIBILITY = "control_center/visibility"
    const val OPEN_SETTINGS = "control_center/open-settings"
    const val OPEN_LINK = "control_center/open-link"

    const val MONITOR_VISIBILITY = "code_health_monitor/visibility"
    const val MONITOR_FILE_ADDED = "code_health_monitor/file_added"
    const val MONITOR_FILE_UPDATED = "code_health_monitor/file_updated"
    const val MONITOR_FILE_REMOVED = "code_health_monitor/file_removed"

    const val DETAILS_VISIBILITY = "code_health_details/visibility"

    const val REVIEW_OR_DELTA_TIMEOUT = "review_or_delta_timeout"
    const val ANALYSIS_PERFORMANCE = "analysis/performance"

    const val ACE_INFO_PRESENTED = "ace_info/presented"
    const val ACE_INFO_ACKNOWLEDGED = "ace_info/acknowledged"
    const val ACE_REFACTOR_REQUESTED = "refactor/requested"
    const val ACE_REFACTOR_PRESENTED = "refactor/presented"
    const val ACE_REFACTOR_APPLIED = "refactor/applied"
    const val ACE_REFACTOR_REJECTED = "refactor/rejected"
    const val ACE_DIFF_SHOWN = "refactor/diff_shown"
    const val ACE_COPY_CODE = "refactor/copy_code"

    const val AUTH_SIGN_IN_STARTED = "auth/sign-in-started"
    const val AUTH_SIGN_IN_COMPLETED = "auth/sign-in-completed"
    const val AUTH_SIGN_IN_CANCELLED = "auth/sign-in-cancelled"
    const val AUTH_SIGN_IN_FAILED = "auth/sign-in-failed"
    const val AUTH_REAUTHORIZE_STARTED = "auth/reauthorize-started"
    const val AUTH_REAUTHORIZE_FAILED = "auth/reauthorize-failed"
    const val AUTH_SIGN_OUT = "auth/sign-out"
    const val AUTH_PAT_SET = "auth/pat-set"
    const val AUTH_PAT_REMOVED = "auth/pat-removed"

    const val STATS = "stats"
}
