package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.util.concurrent.ExecutionException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class JsonRpcErrorDataTest {
    private val bundle = ContractBundle.default
    private lateinit var peer: ScriptedPeer
    private lateinit var connection: JsonRpcConnection

    @Before
    fun setUp() {
        peer = ScriptedPeer()
        connection =
            JsonRpcConnection(
                input = peer.clientInput,
                output = peer.clientOutput,
                onNotification = { _, _ -> },
                onClosed = { },
            )
    }

    @After
    fun tearDown() {
        connection.close()
    }

    @Test
    fun `auth-cancelled yields rpcCode -32803 and dataCode auth-cancelled`() {
        assertErrorData("auth-cancelled", -32803, "auth/cancelled")
    }

    @Test
    fun `auth-invalid-token yields rpcCode -32803 and dataCode auth-invalid-token`() {
        assertErrorData("auth-invalid-token", -32803, "auth/invalid-token")
    }

    @Test
    fun `auth-network yields rpcCode -32803 and dataCode auth-network`() {
        assertErrorData("auth-network", -32803, "auth/network")
    }

    @Test
    fun `auth-not-signed-in yields rpcCode -32803 and dataCode auth-not-signed-in`() {
        assertErrorData("auth-not-signed-in", -32803, "auth/not-signed-in")
    }

    @Test
    fun `auth-oauth-unsupported yields rpcCode -32803 and dataCode auth-oauth-unsupported`() {
        assertErrorData("auth-oauth-unsupported", -32803, "auth/oauth-unsupported")
    }

    @Test
    fun `auth-port-unavailable yields rpcCode -32803 and dataCode auth-port-unavailable`() {
        assertErrorData("auth-port-unavailable", -32803, "auth/port-unavailable")
    }

    @Test
    fun `auth-session-revoked yields rpcCode -32803 and dataCode auth-session-revoked`() {
        assertErrorData("auth-session-revoked", -32803, "auth/session-revoked")
    }

    @Test
    fun `auth-timeout yields rpcCode -32803 and dataCode auth-timeout`() {
        assertErrorData("auth-timeout", -32803, "auth/timeout")
    }

    @Test
    fun `method-not-found yields rpcCode -32601 and null dataCode`() {
        assertErrorData("method-not-found", -32601, null)
    }

    @Test
    fun `minimal yields its rpcCode with null dataCode`() {
        val future = connection.request("test", RpcJson.objectNode())
        val id = peer.nextMessage().path("id").asLong()
        val errorNode = bundle.fixture("json-rpc-error", "minimal") as ObjectNode

        peer.send(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to id,
                "error" to RpcJson.mapper.treeToValue(errorNode, Map::class.java),
            ),
        )

        val error = assertFails(future)
        assertEquals(-32603, error.rpcCode)
        assertNull(error.dataCode)
    }

    @Test
    fun `full yields its rpcCode with null dataCode`() {
        val future = connection.request("test", RpcJson.objectNode())
        val id = peer.nextMessage().path("id").asLong()
        val errorNode = bundle.fixture("json-rpc-error", "full") as ObjectNode

        peer.send(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to id,
                "error" to RpcJson.mapper.treeToValue(errorNode, Map::class.java),
            ),
        )

        val error = assertFails(future)
        assertEquals(-32603, error.rpcCode)
        assertNull(error.dataCode)
    }

    @Test
    fun `internal-error yields its rpcCode with null dataCode`() {
        val future = connection.request("test", RpcJson.objectNode())
        val id = peer.nextMessage().path("id").asLong()
        val errorNode = bundle.fixture("json-rpc-error", "internal-error") as ObjectNode

        peer.send(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to id,
                "error" to RpcJson.mapper.treeToValue(errorNode, Map::class.java),
            ),
        )

        val error = assertFails(future)
        assertEquals(-32603, error.rpcCode)
        assertNull(error.dataCode)
    }

    @Test
    fun `request-cancelled yields its rpcCode with null dataCode`() {
        val future = connection.request("test", RpcJson.objectNode())
        val id = peer.nextMessage().path("id").asLong()
        val errorNode = bundle.fixture("json-rpc-error", "request-cancelled") as ObjectNode

        peer.send(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to id,
                "error" to RpcJson.mapper.treeToValue(errorNode, Map::class.java),
            ),
        )

        val error = assertFails(future)
        assertEquals(-32800, error.rpcCode)
        assertNull(error.dataCode)
    }

    private fun assertErrorData(
        variant: String,
        expectedRpcCode: Int,
        expectedDataCode: String?,
    ) {
        val future = connection.request("test", RpcJson.objectNode())
        val id = peer.nextMessage().path("id").asLong()
        val errorNode = bundle.fixture("json-rpc-error", variant) as ObjectNode

        peer.send(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to id,
                "error" to RpcJson.mapper.treeToValue(errorNode, Map::class.java),
            ),
        )

        val error = assertFails(future)
        assertEquals(expectedRpcCode, error.rpcCode)
        assertEquals(expectedDataCode, error.dataCode)
    }

    private fun assertFails(future: java.util.concurrent.CompletableFuture<JsonNode>): JsonRpcException =
        try {
            future.get(5, java.util.concurrent.TimeUnit.SECONDS)
            throw AssertionError("Expected failure")
        } catch (e: ExecutionException) {
            e.cause as JsonRpcException
        }
}
