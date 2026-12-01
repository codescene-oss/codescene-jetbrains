package com.codescene.jetbrains.core.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthFlowTest {
    @Test
    fun `idle flow gives summary`() {
        val flow = IDLE_FLOW
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = true,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("summary", nextStep(flow, inputs))
    }

    @Test
    fun `not signed in gives summary for idle`() {
        val flow = IDLE_FLOW
        val inputs =
            FlowInputs(
                signedIn = false,
                accountCount = 1,
                linkedProjectPresent = true,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("summary", nextStep(flow, inputs))
    }

    @Test
    fun `not signed in gives summary for sign-in flow`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = false,
                accountCount = 1,
                linkedProjectPresent = true,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("summary", nextStep(flow, inputs))
    }

    @Test
    fun `not signed in gives summary for manual-account flow`() {
        val flow =
            FlowState(kind = FlowKind.MANUAL_ACCOUNT, resolved = false, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = false,
                accountCount = 2,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("summary", nextStep(flow, inputs))
    }

    @Test
    fun `not signed in gives summary for manual-project flow`() {
        val flow =
            FlowState(kind = FlowKind.MANUAL_PROJECT, resolved = false, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = false,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("summary", nextStep(flow, inputs))
    }

    @Test
    fun `manual-account gives pick-account when not chosen`() {
        val flow =
            FlowState(kind = FlowKind.MANUAL_ACCOUNT, resolved = false, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 2,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("pick-account", nextStep(flow, inputs))
    }

    @Test
    fun `manual-account gives done once chosen`() {
        val flow =
            FlowState(kind = FlowKind.MANUAL_ACCOUNT, resolved = false, accountChosen = true, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 2,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("done", nextStep(flow, inputs))
    }

    @Test
    fun `manual-project gives pick-project`() {
        val flow =
            FlowState(kind = FlowKind.MANUAL_PROJECT, resolved = false, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("pick-project", nextStep(flow, inputs))
    }

    @Test
    fun `sign-in that is unresolved gives resolving`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = false, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("resolving", nextStep(flow, inputs))
    }

    @Test
    fun `several accounts with no link gives pick-account`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 2,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("pick-account", nextStep(flow, inputs))
    }

    @Test
    fun `chosen account skips pick-account`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = true, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 2,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("pick-project", nextStep(flow, inputs))
    }

    @Test
    fun `linked project skips pick-account even with multiple accounts`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 2,
                linkedProjectPresent = true,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("done", nextStep(flow, inputs))
    }

    @Test
    fun `repo with projects and no link gives pick-project`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("pick-project", nextStep(flow, inputs))
    }

    @Test
    fun `skip gives done`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = true)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 1,
            )
        assertEquals("done", nextStep(flow, inputs))
    }

    @Test
    fun `no repo gives done`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = false,
                projectCount = 1,
            )
        assertEquals("done", nextStep(flow, inputs))
    }

    @Test
    fun `no projects gives done`() {
        val flow = FlowState(kind = FlowKind.SIGN_IN, resolved = true, accountChosen = false, projectSkipped = false)
        val inputs =
            FlowInputs(
                signedIn = true,
                accountCount = 1,
                linkedProjectPresent = false,
                repoPresent = true,
                projectCount = 0,
            )
        assertEquals("done", nextStep(flow, inputs))
    }

    @Test
    fun `flowKindFor maps account screen`() {
        assertEquals(FlowKind.MANUAL_ACCOUNT, flowKindFor("account"))
    }

    @Test
    fun `flowKindFor maps project screen`() {
        assertEquals(FlowKind.MANUAL_PROJECT, flowKindFor("project"))
    }

    @Test
    fun `flowKindFor maps null to idle`() {
        assertEquals(FlowKind.IDLE, flowKindFor(null))
    }

    @Test
    fun `flowKindFor maps unknown value to idle`() {
        assertEquals(FlowKind.IDLE, flowKindFor("unknown"))
        assertEquals(FlowKind.IDLE, flowKindFor(""))
        assertEquals(FlowKind.IDLE, flowKindFor("home"))
    }
}
