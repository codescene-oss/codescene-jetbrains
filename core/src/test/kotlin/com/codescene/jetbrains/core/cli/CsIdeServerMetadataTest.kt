package com.codescene.jetbrains.core.cli

import org.junit.Assert.assertEquals
import org.junit.Test

class CsIdeServerMetadataTest {
    @Test
    fun `fromStartParams reads sha, version and capabilities`() {
        val params =
            RpcJson.mapper.readTree(
                """{"sha":"abc123","version":"1.0.109","capabilities":["auth-v1","watch"]}""",
            )

        assertEquals(
            CsIdeServerMetadata("abc123", "1.0.109", setOf("auth-v1", "watch")),
            CsIdeServerMetadata.fromStartParams(params),
        )
    }

    @Test
    fun `fromStartParams defaults missing fields to empty`() {
        val params = RpcJson.mapper.readTree("""{"capabilities":"auth-v1"}""")

        assertEquals(CsIdeServerMetadata("", "", emptySet()), CsIdeServerMetadata.fromStartParams(params))
    }
}
