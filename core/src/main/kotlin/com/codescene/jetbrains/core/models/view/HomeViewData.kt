package com.codescene.jetbrains.core.models.view

import com.codescene.jetbrains.core.models.shared.AnalysisJob
import com.codescene.jetbrains.core.models.shared.Range
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class HomeData( // Code Health Monitor
    val user: User? = null,
    val commitBaseline: String? = null, // "default" | "HEAD" | "branchCreate"
    val showOnboarding: Boolean = false,
    val jobs: List<AnalysisJob> = emptyList(),
    val analysisState: String? = null,
    val totalCount: Int? = null,
    val remainingCount: Int? = null,
    val fileDeltaData: List<FileDeltaData> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val reportBugLink: String? = null,
)

@Serializable
data class User(
    val name: String,
)

@Serializable
data class FileDeltaData(
    val file: File,
    val delta: DeltaForFile,
)

@Serializable
data class DeltaForFile(
    @SerialName("old-score") val oldScore: Double?,
    @SerialName("new-score") val newScore: Double?,
    @SerialName("score-change") val scoreChange: Double,
    @SerialName("file-level-findings") val fileLevelFindings: List<ChangeDetail>,
    @SerialName("function-level-findings") val functionLevelFindings: List<FunctionFinding>,
)

@Serializable
data class ChangeDetail(
    val line: Int?,
    val category: String,
    val description: String,
    @SerialName("change-type") val changeType: String, // "introduced" | "fixed" | "improved" | "degraded" | "unchanged"
)

@Serializable
data class FunctionFinding(
    val function: FunctionInfo,
    @SerialName("change-details") val changeDetails: List<ChangeDetail>,
)

@Serializable
data class File(
    val fileName: String,
)

@Serializable
data class FunctionInfo(
    val name: String?,
    val range: Range?,
)
