package com.codescene.jetbrains.core.telemetry

fun kebabCase(key: String): String {
    var result = key.replace(Regex("([a-z0-9])([A-Z])"), "$1-$2")
    result = result.replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1-$2")
    return result.lowercase()
}

fun kebabKeys(value: Any?): Any? =
    when (value) {
        is Map<*, *> -> {
            val result = LinkedHashMap<Any?, Any?>()
            value.forEach { (k, v) ->
                val newKey = if (k is String) kebabCase(k) else k
                result[newKey] = kebabKeys(v)
            }
            result
        }
        is List<*> -> value.map { kebabKeys(it) }
        is Iterable<*> -> value.map { kebabKeys(it) }
        else -> value
    }
