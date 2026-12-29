package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

const val STUDIO_SCHEMA_VERSION = "3.0.0"
const val STUDIO_DB_NAME = "artyverse_omni_db"
const val DEFAULT_PROJECT_ID = "proj_artyverse_main"

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val schemaVersion: String = STUDIO_SCHEMA_VERSION,
    val activeModel: String = "gemini-4-hydrogen",
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "files")
data class StudioFileEntity(
    @PrimaryKey val id: String,
    val projectId: String = DEFAULT_PROJECT_ID,
    val path: String,
    val language: String,
    val category: String,
    val content: String,
    val lastSyncedSha: String? = null,
    val crdtVersion: Long = 1L,
    val updatedBy: String = "local",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val projectId: String = DEFAULT_PROJECT_ID,
    val label: String,
    val filesJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val projectId: String = DEFAULT_PROJECT_ID,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val modelTag: String = "",
    val patchesJson: String = "[]",
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mock_db")
data class MockDbEntity(
    @PrimaryKey val id: String, // "$projectId::$collectionKey"
    val projectId: String = DEFAULT_PROJECT_ID,
    val collectionKey: String, // e.g. "api/users"
    val recordsJson: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun keyFor(projectId: String, collectionKey: String): String = "$projectId::$collectionKey"
    }
}

// Isolated secrets table — NEVER logged, NEVER exported, NEVER pushed to GitHub
@Entity(tableName = "secrets")
data class SecretEntity(
    @PrimaryKey val keyName: String,
    val secretValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)

// Network traffic recorder entry captured from Live Sandbox fetch('/api/*') & INSPECT executions
data class NetworkRequestRecord(
    val id: String,
    val method: String,
    val url: String,
    val status: Int,
    val latencyMs: Long,
    val source: String, // "SANDBOX" | "INSPECT"
    val requestBody: String = "",
    val responseBody: String = "",
    val headers: Map<String, String> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis()
)

// Domain models
data class CodePatch(
    val id: String,
    val filePath: String,
    val language: String,
    val newContent: String,
    val oldContent: String?,
    val status: PatchStatus = PatchStatus.PENDING,
    val snapshotId: String? = null,
    val secretStrippedCount: Int = 0
)

enum class PatchStatus {
    PENDING,
    APPLIED,
    REVERTED
}

data class ConsoleEntry(
    val id: String,
    val level: ConsoleLevel,
    val message: String,
    val detail: String = "",
    val sourceFile: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

enum class ConsoleLevel { LOG, INFO, WARN, ERR }

enum class StudioTab(val label: String) {
    CHAT("CHAT"),
    CODE("CODE"),
    PREVIEW("PREVIEW"),
    INSPECT("INSPECT"),
    TESTS("TESTS"),
    GIT("GIT")
}

enum class DeviceViewport(val label: String, val widthDp: Int?, val heightDp: Int?) {
    MOBILE("390×844", 390, 844),
    TABLET("768×1024", 768, 1024),
    DESKTOP("100%", null, null)
}

enum class AiProviderMode(val label: String) {
    FIREBASE_GEMINI("GEMINI (APP CHECK)"),
    OPENAI_COMPAT("OPENAI-COMPAT (BYOK)")
}

data class SecretConfig(
    val openaiBaseUrl: String = "https://api.openai.com/v1",
    val openaiModel: String = "gpt-4o-mini",
    val openaiApiKey: String = "",
    val githubPat: String = "",
    val collabRelayUrl: String = "",
    val collabDisplayName: String = "Architect"
)

data class PromptChip(
    val id: String,
    val label: String,
    val prompt: String
)

data class GitDiffItem(
    val path: String,
    val status: String, // "ADDED" | "MODIFIED" | "DELETED" | "STRIPPED"
    val reason: String = ""
)

data class ToastMessage(
    val id: String,
    val text: String,
    val isError: Boolean = false
)

enum class StudioBackdropMode(val label: String, val scrimAlpha: Float) {
    AURORA_GLASS("AURORA", 0.72f),
    BALANCED_SAPPHIRE("BALANCED", 0.86f),
    STEALTH_DARK("STEALTH", 0.96f)
}

enum class StudioOverlay {
    NONE,
    PROJECTS,
    COMMAND_PALETTE,
    SETTINGS,
    EXPORT,
    COLLAB,
    DIFF_VIEW,
    NEW_FILE,
    METRICS,
    SNIPPETS,
    GLOBAL_SEARCH
}
