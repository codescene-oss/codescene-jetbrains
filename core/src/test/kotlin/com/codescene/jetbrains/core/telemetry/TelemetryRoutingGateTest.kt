package com.codescene.jetbrains.core.telemetry

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryRoutingGateTest {
    private val sent = mutableListOf<String>()

    private fun TestScope.gate(maxHeld: Int = 100) =
        TelemetryRoutingGate<String>(
            timerScope = backgroundScope,
            send = { sent.add(it) },
            isFirst = { it == "start" },
            maxHeld = maxHeld,
        )

    @Test
    fun `sends straight away when nothing holds it`() =
        runTest {
            gate().submit("a")

            assertEquals(listOf("a"), sent)
        }

    @Test
    fun `holds events until ready and then sends them in order`() =
        runTest {
            val gate = gate()
            val generation = gate.hold()

            gate.submit("a")
            gate.submit("b")
            assertEquals(emptyList<String>(), sent)

            gate.ready(generation)
            gate.submit("c")

            assertEquals(listOf("a", "b", "c"), sent)
        }

    @Test
    fun `an older generation does not release a newer hold`() =
        runTest {
            val gate = gate()
            val first = gate.hold()
            gate.hold()

            gate.submit("a")
            gate.ready(first)

            assertEquals(emptyList<String>(), sent)
        }

    @Test
    fun `releases by itself after 15 seconds`() =
        runTest {
            val gate = gate()
            gate.hold()
            gate.submit("a")

            advanceTimeBy(14_999)
            runCurrent()
            assertEquals(emptyList<String>(), sent)

            advanceTimeBy(2)
            runCurrent()
            assertEquals(listOf("a"), sent)
        }

    @Test
    fun `sends session start first`() =
        runTest {
            val gate = gate()
            val generation = gate.hold()

            gate.submit("a")
            gate.submit("start")
            gate.submit("b")
            gate.ready(generation)

            assertEquals(listOf("start", "a", "b"), sent)
        }

    @Test
    fun `keeps at most maxHeld events by dropping the oldest but never session start`() =
        runTest {
            val gate = gate(maxHeld = 3)
            val generation = gate.hold()

            listOf("start", "a", "b", "c", "d").forEach(gate::submit)
            gate.ready(generation)

            assertEquals(listOf("start", "c", "d"), sent)
        }

    @Test
    fun `holds 100 events by default`() =
        runTest {
            val gate = TelemetryRoutingGate<String>(timerScope = backgroundScope, send = { sent.add(it) })
            val generation = gate.hold()

            (1..101).forEach { gate.submit("e$it") }
            gate.ready(generation)

            assertEquals((2..101).map { "e$it" }, sent)
        }

    @Test
    fun `close releases held events and stops later holds`() =
        runTest {
            val gate = gate()
            gate.hold()
            gate.submit("a")

            gate.close()
            gate.hold()
            gate.submit("b")

            assertEquals(listOf("a", "b"), sent)
        }
}
