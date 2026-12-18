package com.codescene.jetbrains.core.aiprompt

import com.codescene.jetbrains.core.models.shared.Fn
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed interface AiPromptTarget {
    val kind: String

    @Serializable
    @SerialName("function")
    data class Function(
        val fileName: String,
        val fn: Fn? = null,
        val fnToRefactor: FnToRefactor? = null,
    ) : AiPromptTarget {
        override val kind: String get() = "function"
    }

    @Serializable
    @SerialName("file")
    data class File(
        val fileName: String,
    ) : AiPromptTarget {
        override val kind: String get() = "file"
    }

    @Serializable
    @SerialName("goal")
    data class Goal(
        val goalId: Long,
        val path: String,
    ) : AiPromptTarget {
        override val kind: String get() = "goal"
    }
}

@Serializable
data class FnToRefactor(
    val name: String? = null,
    val range: FnToRefactorRange? = null,
)

@Serializable
data class FnToRefactorRange(
    @SerialName("start-line") val startLine: Int? = null,
    @SerialName("end-line") val endLine: Int? = null,
)

@Serializable
data class PayloadSmell(
    val category: String,
    val details: String? = null,
    val line: Int? = null,
    val guidance: String? = null,
)

@Serializable
data class AiPromptPayload(
    val target: AiPromptTarget,
    val smells: List<PayloadSmell>? = null,
    val smellGuidance: List<SmellGuidance>? = null,
)
