package com.codescene.jetbrains.core.auth

enum class FlowKind {
    IDLE,
    SIGN_IN,
    MANUAL_ACCOUNT,
    MANUAL_PROJECT,
}

data class FlowState(
    val kind: FlowKind,
    val resolved: Boolean,
    val accountChosen: Boolean,
    val projectSkipped: Boolean,
)

val IDLE_FLOW =
    FlowState(
        kind = FlowKind.IDLE,
        resolved = false,
        accountChosen = false,
        projectSkipped = false,
    )

enum class AuthSurface {
    MONITOR,
    AUTH,
}

fun flowKindFor(screen: String?): FlowKind =
    when (screen) {
        "account" -> FlowKind.MANUAL_ACCOUNT
        "project" -> FlowKind.MANUAL_PROJECT
        else -> FlowKind.IDLE
    }

data class FlowInputs(
    val signedIn: Boolean,
    val accountCount: Int,
    val linkedProjectPresent: Boolean,
    val repoPresent: Boolean,
    val projectCount: Int,
)

fun nextStep(
    flow: FlowState,
    inputs: FlowInputs,
): String {
    if (flow.kind == FlowKind.IDLE || !inputs.signedIn) return "summary"
    return when (flow.kind) {
        FlowKind.MANUAL_ACCOUNT -> if (flow.accountChosen) "done" else "pick-account"
        FlowKind.MANUAL_PROJECT -> "pick-project"
        else -> signInStep(flow, inputs)
    }
}

private fun signInStep(
    flow: FlowState,
    inputs: FlowInputs,
): String {
    if (!flow.resolved) return "resolving"
    if (needsAccountPick(flow, inputs)) return "pick-account"
    return if (needsProjectPick(flow, inputs)) "pick-project" else "done"
}

private fun needsAccountPick(
    flow: FlowState,
    inputs: FlowInputs,
): Boolean = inputs.accountCount > 1 && !inputs.linkedProjectPresent && !flow.accountChosen

private fun needsProjectPick(
    flow: FlowState,
    inputs: FlowInputs,
): Boolean = inputs.repoPresent && inputs.projectCount > 0 && !inputs.linkedProjectPresent && !flow.projectSkipped
