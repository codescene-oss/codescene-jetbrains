package com.codescene.jetbrains.core.auth

import java.util.concurrent.atomic.AtomicBoolean

const val SIGN_IN_NUDGE = "Sign in to CodeScene in your browser to connect the extension to your account."
const val SIGN_IN_NUDGE_SIGN_IN = "Sign in"
const val SIGN_IN_NUDGE_DONT_SHOW_AGAIN = "Don't show again"

private const val INVALID_TOKEN = "auth/invalid-token"

fun shouldNudge(snapshot: AuthSnapshot): Boolean {
    val status = snapshot.status ?: return false
    if (!snapshot.active || state(status) != "signed-out") return false
    if (envTokenPresent(status) || oauthSupported(status) == false) return false
    val code = errorCode(status)
    return code == null || code == INVALID_TOKEN
}

class SignInNudgeGate(
    private val dismissed: () -> Boolean,
) {
    private val shown = AtomicBoolean(false)

    fun tryShow(snapshot: AuthSnapshot): Boolean {
        if (dismissed() || !shouldNudge(snapshot)) return false
        return shown.compareAndSet(false, true)
    }
}
