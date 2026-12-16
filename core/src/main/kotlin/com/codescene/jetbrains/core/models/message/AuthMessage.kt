package com.codescene.jetbrains.core.models.message

sealed class AuthMessage {
    abstract val messageType: String

    data class OpenAuth(
        val screen: String?,
    ) : AuthMessage() {
        override val messageType: String = AuthMessages.OPEN_AUTH.value
    }

    data object AuthClose : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_CLOSE.value
    }

    data object AuthSkipProject : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_SKIP_PROJECT.value
    }

    data object HideSignInBanner : AuthMessage() {
        override val messageType: String = AuthMessages.HIDE_SIGN_IN_BANNER.value
    }

    data object AuthSignIn : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_SIGN_IN.value
    }

    data object AuthOpenBrowserAgain : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_OPEN_BROWSER_AGAIN.value
    }

    data object AuthSignOut : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_SIGN_OUT.value
    }

    data object AuthRetry : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_RETRY.value
    }

    data class SelectAccount(
        val accountId: String,
    ) : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_SELECT_ACCOUNT.value
    }

    data class LinkProject(
        val projectId: String?,
    ) : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_LINK_PROJECT.value
    }

    data class SetAccessToken(
        val token: String,
    ) : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_SET_ACCESS_TOKEN.value
    }

    data object AuthRemoveAccessToken : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_REMOVE_ACCESS_TOKEN.value
    }

    data object AuthOpenServerSetting : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_OPEN_SERVER_SETTING.value
    }

    data object AuthOpenPatPage : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_OPEN_PAT_PAGE.value
    }

    data object AuthReauthorize : AuthMessage() {
        override val messageType: String = AuthMessages.AUTH_REAUTHORIZE.value
    }
}
