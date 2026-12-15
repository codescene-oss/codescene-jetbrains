package com.codescene.jetbrains.core.cli

import com.fasterxml.jackson.databind.JsonNode

data class CsIdeServerMetadata(
    val sha: String,
    val version: String,
    val capabilities: Set<String> = emptySet(),
) {
    companion object {
        fun fromStartParams(params: JsonNode): CsIdeServerMetadata =
            CsIdeServerMetadata(
                sha = RpcJson.text(params, "sha").orEmpty(),
                version = RpcJson.text(params, "version").orEmpty(),
                capabilities =
                    params
                        .get("capabilities")
                        ?.takeIf { it.isArray }
                        ?.map { it.asText() }
                        ?.toSet() ?: emptySet(),
            )
    }
}
