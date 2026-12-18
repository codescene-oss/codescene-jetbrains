package com.codescene.jetbrains.core.models.message

enum class LifecycleMessages(
    val value: String,
) {
    INIT("init"),
    UPDATE_RENDERER("update-renderer"),
}

enum class PanelMessages(
    val value: String,
) {
    OPEN_DOCS_FOR_FUNCTION("open-docs-for-function"),
}

enum class EditorMessages(
    val value: String,
) {
    OPEN_LINK("open-link"), // Custom message appended on script initialization,
    OPEN_SETTINGS("open-settings"),
    GOTO_FUNCTION_LOCATION("goto-function-location"),
}

enum class AuthMessages(
    val value: String,
) {
    OPEN_AUTH("open-auth"),
    AUTH_CLOSE("auth-close"),
    AUTH_SKIP_PROJECT("auth-skip-project"),
    HIDE_SIGN_IN_BANNER("hide-sign-in-banner"),
    AUTH_SIGN_IN("auth-sign-in"),
    AUTH_OPEN_BROWSER_AGAIN("auth-open-browser-again"),
    AUTH_SIGN_OUT("auth-sign-out"),
    AUTH_RETRY("auth-retry"),
    AUTH_SELECT_ACCOUNT("auth-select-account"),
    AUTH_LINK_PROJECT("auth-link-project"),
    AUTH_SET_ACCESS_TOKEN("auth-set-access-token"),
    AUTH_REMOVE_ACCESS_TOKEN("auth-remove-access-token"),
    AUTH_OPEN_SERVER_SETTING("auth-open-server-setting"),
    AUTH_OPEN_PAT_PAGE("auth-open-pat-page"),
    AUTH_REAUTHORIZE("auth-reauthorize"),
}

enum class ObjectivesMessages(
    val value: String,
) {
    GOAL_WORK_SESSION_START("goal-work-session-start"),
}

enum class AiPromptMessages(
    val value: String,
) {
    OPEN_AI_CHAT("open-ai-chat"),
    COPY_AI_PROMPT("copy-ai-prompt"),
}

enum class UnsupportedMessages(
    val value: String,
) {
    SHOW_LOGOUTPUT("showLogoutput"),
    COMMIT_BASELINE("commitBaseline"),
    OPEN_CODE_HEALTH_VIEW("open-code-health-view"),
    CLOSE_ONBOARDING("close-onboarding"),
    SHOW_ONBOARDING("show-onboarding"),
    OPEN_HOME("open-home"),
    STOP_ANALYSIS("stop-analysis"),
    START_ANALYSIS("start-analysis"),
    FIX_GOAL("fix-goal"),
    APPLY("apply"),
    CANCEL("cancel"),
    CLOSE("close"),
    RETRY("retry"),
    REJECT("reject"),
    COPY_CODE("copyCode"),
    ACKNOWLEDGED("acknowledged"),
    REQUEST_AND_PRESENT_REFACTORING("request-and-present-refactoring"),
    SHOW_DIFF("showDiff"),
}
