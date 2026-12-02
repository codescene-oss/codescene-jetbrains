package com.codescene.jetbrains.core.util

object TelemetryEvents {
    const val SESSION_STARTED = "session/started"
    const val SESSION_ENDED = "session/ended"

    const val OPEN_DOCS_PANEL = "docs/open-interactive-panel"

    const val OPEN_SETTINGS = "code-health-monitor/open-settings"
    const val OPEN_LINK = "code-health-monitor/open-link"

    const val MONITOR_VISIBILITY = "code-health-monitor/visibility"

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
}
