package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val text: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ExecutionPath(val wireName: String, val label: String) {
    FAST("FAST", "FAST PATH"),
    DEEP("DEEP", "DEEP PATH")
}

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    SUMMARY("Summary"),
    PROJECT("Project"),
    DECISION("Decision"),
    RESEARCH("Research"),
    NOTE("Note"),
    COMMITMENT("Commitment"),
    ROUTINE("Routine")
}

enum class TaskPriority(val label: String) {
    LOW("Low"), MEDIUM("Medium"), HIGH("High"), CRITICAL("Critical")
}

enum class TaskStatus(val label: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    PAUSED("Paused"),
    MISSED("Missed")
}

enum class TaskCategory(val label: String) {
    TASK("Task"),
    REMINDER("Reminder"),
    ROUTINE("Routine"),
    FOCUS("Focus"),
    OVERNIGHT("Overnight")
}

enum class WorkflowKind(val label: String) {
    WORKFLOW("Workflow"),
    SKILL("Skill"),
    OVERNIGHT_REPORT("Overnight Report")
}

enum class StudioDomain(val label: String) {
    RESEARCH("Research"),
    CREATOR("Creator"),
    DEVELOPER("Developer")
}

enum class StudioStatus(val label: String) {
    IDEA("Idea"), DRAFT("Draft"), REVIEW("Review"), READY("Ready"), ARCHIVED("Archived")
}

enum class ProviderKind(val label: String, val defaultUrl: String, val defaultModel: String, val paidWarning: Boolean) {
    GEMINI_AI_LOGIC("Firebase AI Logic (Gemini)", "", "gemini-4-hydrogen", false),
    OPENAI_COMPAT("OpenAI-Compatible API", "https://api.openai.com/v1", "gpt-4o-mini", true),
    ANTHROPIC_COMPAT("Anthropic-Compatible API", "https://api.anthropic.com/v1", "claude-3-5-sonnet-latest", true),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "google/gemini-2.5-flash", true),
    LOCAL_OLLAMA("Local AI (Ollama / LM Studio)", "http://127.0.0.1:11434/v1", "llama3.2", false),
    MCP_SERVER("MCP Remote Server", "https://", "mcp-tools", false)
}

enum class RiskLevel { LOW, MEDIUM, HIGH }

enum class AuditStatus {
    PREVIEW, PENDING_APPROVAL, APPROVED, DENIED, EXECUTED, STOPPED, FAILED
}

data class SpecialistAgent(
    val id: String,
    val name: String,
    val moduleTag: String,
    val roleSummary: String,
    val preferredPath: ExecutionPath,
    val systemPrompt: String
)

val ITACHI_AGENTS: List<SpecialistAgent> = listOf(
    SpecialistAgent(
        id = "cortex",
        name = "CORTEX Core",
        moduleTag = "CENTRAL",
        roleSummary = "Intent classification, Fast/Deep routing, planning & synthesis.",
        preferredPath = ExecutionPath.FAST,
        systemPrompt = "You are CORTEX, the central intelligence engine of Project Itachi Mobile. Classify intent clearly, keep fast answers concise, break complex tasks into numbered steps, and never fabricate facts or unverified actions."
    ),
    SpecialistAgent(
        id = "strategist",
        name = "Strategist",
        moduleTag = "PLANNING",
        roleSummary = "Multi-step workflows, priorities, risks, and decision tradeoffs.",
        preferredPath = ExecutionPath.DEEP,
        systemPrompt = "You are the Strategist agent of Project Itachi Mobile. Produce structured plans with assumptions, tradeoffs, verification checkpoints, and concrete next steps."
    ),
    SpecialistAgent(
        id = "researcher",
        name = "Researcher",
        moduleTag = "RESEARCH",
        roleSummary = "Separates Verified Facts, Estimates, Hypotheses & Missing Info.",
        preferredPath = ExecutionPath.DEEP,
        systemPrompt = "You are the Research agent. Strictly distinguish Verified Facts, Estimates, Hypotheses, and Missing Information. Never invent URLs, citations, or search results."
    ),
    SpecialistAgent(
        id = "coder",
        name = "Systems Coder",
        moduleTag = "DEV STUDIO",
        roleSummary = "Kotlin, Android APIs, architecture reviews, and release checklists.",
        preferredPath = ExecutionPath.DEEP,
        systemPrompt = "You are the Systems Coder agent for Android & software engineering. Deliver clean, safe, idiomatic code with edge-case handling and test considerations."
    ),
    SpecialistAgent(
        id = "creator",
        name = "Creator Studio",
        moduleTag = "CREATOR",
        roleSummary = "Scripts, hooks, content calendars, and publishing checklists.",
        preferredPath = ExecutionPath.FAST,
        systemPrompt = "You are the Creator Studio agent. Help draft engaging scripts, video outlines, titles, descriptions, and publishing checklists tailored to the user's audience."
    ),
    SpecialistAgent(
        id = "verifier",
        name = "GUARDIAN Verifier",
        moduleTag = "SECURITY",
        roleSummary = "Safety audit, dry-run validation, permission checks, and recovery.",
        preferredPath = ExecutionPath.FAST,
        systemPrompt = "You are the GUARDIAN Verifier agent. Review proposed device/automation steps for risks, required permissions, irreversibility, and clear approval checkpoints."
    )
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "bn",
    val cloudSyncEnabled: Boolean = true,
    val dailyRequestLimit: Long = 200L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "NOTE",
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "default",
    val role: String = "USER",
    val text: String = "",
    val path: String = "FAST",
    val agentId: String = "cortex",
    val modelUsed: String = "gemini-4-hydrogen",
    val language: String = "bn",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val details: String = "",
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val category: String = "TASK",
    val repeatRule: String = "",
    val dueEpochMs: Long = 0L,
    val overnightAllowed: Boolean = false,
    val lastResult: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkflowItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val trigger: String = "",
    val steps: List<String> = emptyList(),
    val requiredPermissions: List<String> = emptyList(),
    val requiresApproval: Boolean = true,
    val paused: Boolean = false,
    val kind: String = "WORKFLOW",
    val lastResult: String = "",
    val attemptedCount: Long = 0L,
    val completedCount: Long = 0L,
    val pendingApprovals: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioItem(
    @DocumentId val id: String = "",
    val domain: String = "RESEARCH",
    val title: String = "",
    val body: String = "",
    val status: String = "DRAFT",
    val verifiedFacts: String = "",
    val estimates: String = "",
    val hypotheses: String = "",
    val missingInfo: String = "",
    val checklist: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProviderConfig(
    @DocumentId val id: String = "",
    val name: String = "",
    val kind: String = "GEMINI_AI_LOGIC",
    val baseUrl: String = "",
    val modelName: String = "gemini-4-hydrogen",
    val enabled: Boolean = true,
    val priority: Long = 1L,
    val lastLatencyMs: Long = 0L,
    val lastStatus: String = "READY",
    val requiresPaidWarning: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditEntry(
    @DocumentId val id: String = "",
    val module: String = "GUARDIAN",
    val action: String = "",
    val riskLevel: String = "LOW",
    val status: String = "EXECUTED",
    val reason: String = "",
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AppPreferences(
    val darkTheme: Boolean = true,
    val languageCode: String = "bn",
    val voiceSpeed: Float = 1.0f,
    val cloudSyncEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val dailyRequestLimit: Int = 200,
    val extraSpendBudgetUsd: Double = 0.0,
    val avieSizeDp: Int = 56,
    val avieOpacity: Float = 0.94f,
    val avieDockRight: Boolean = true,
    val activeProviderId: String = "default_gemini",
    val apiRequestsToday: Int = 0,
    val lastLatencyMs: Long = 0L
)

data class ResearchAnalysisResult(
    val title: String,
    val summary: String,
    val verifiedFacts: String,
    val estimates: String,
    val hypotheses: String,
    val missingInfo: String
)

data class TestChecklistItem(
    val number: Int,
    val title: String,
    val expectation: String,
    val passed: Boolean = false
)

inline fun <reified T : Enum<T>> safeEnum(raw: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
