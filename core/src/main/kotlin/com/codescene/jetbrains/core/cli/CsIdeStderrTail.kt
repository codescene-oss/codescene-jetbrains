package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import java.nio.charset.StandardCharsets

class CsIdeStderrTail(
    private val logger: ILogger,
) {
    private val lock = Any()
    private val buffer = StringBuilder()

    fun startReader(process: CsIdeProcess) {
        Thread({
            val bytes = ByteArray(4096)
            val stream = process.stderr
            while (true) {
                val read =
                    try {
                        stream.read(bytes)
                    } catch (_: Exception) {
                        break
                    }
                if (read < 0) break
                append(String(bytes, 0, read, StandardCharsets.UTF_8))
            }
        }, "cs-ide-stderr").apply {
            isDaemon = true
            start()
        }
    }

    fun tail(): String =
        synchronized(lock) {
            buffer.toString()
        }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
    }

    private fun append(chunk: String) {
        logger.debug("cs-ide stderr: ${chunk.trimEnd()}", SERVICE)
        synchronized(lock) {
            buffer.append(chunk)
            if (buffer.length > TAIL_LIMIT) {
                buffer.delete(0, buffer.length - TAIL_LIMIT)
            }
        }
    }

    private companion object {
        private const val SERVICE = "CsIdeServer"
        private const val TAIL_LIMIT = 4_000
    }
}
