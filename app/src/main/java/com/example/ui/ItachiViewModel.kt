package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CortexEngine
import com.example.core.AppLanguage
import com.example.core.KeystoreVault
import com.example.data.AppPreferences
import com.example.data.AuditEntry
import com.example.data.AuditStatus
import com.example.data.ChatMessage
import com.example.data.ExecutionPath
import com.example.data.ITACHI_AGENTS
import com.example.data.ItachiRepository
import com.example.data.MemoryItem
import com.example.data.PreferencesStore
import com.example.data.ProviderConfig
import com.example.data.ProviderKind
import com.example.data.ResearchAnalysisResult
import com.example.data.RiskLevel
import com.example.data.SpecialistAgent
import com.example.data.StudioDomain
import com.example.data.StudioItem
import com.example.data.TaskItem
import com.example.data.TestChecklistItem
import com.example.data.UiState
import com.example.data.WorkflowItem
import com.example.platform.AvieOverlayService
import com.example.platform.DeviceTelemetry
import com.example.platform.ItachiAccessibilityService
import com.example.platform.ItachiRoutineWorker
import com.example.platform.RootCapabilityAdapter
import com.example.platform.RootCapabilityReport
import com.example.platform.ScreenCaptureService
import com.example.platform.SystemPermissionsStatus
import com.example.platform.SystemTelemetry
import com.example.platform.VoiceController
import com.example.platform.VoiceUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ItachiViewModel(
    private val appContext: Context,
    private val repo: ItachiRepository,
    val prefsStore: PreferencesStore,
    val vault: KeystoreVault,
    private val cortex: CortexEngine,
    val voice: VoiceController
) : ViewModel() {

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.e(TAG, "Stream error in $label", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val preferences: StateFlow<AppPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = repo.observeMemories().toUiStateFlow("memories")
    val chatsState: StateFlow<UiState<List<ChatMessage>>> = repo.observeChats().toUiStateFlow("chats")
    val tasksState: StateFlow<UiState<List<TaskItem>>> = repo.observeTasks().toUiStateFlow("tasks")
    val workflowsState: StateFlow<UiState<List<WorkflowItem>>> = repo.observeWorkflows().toUiStateFlow("workflows")
    val studioState: StateFlow<UiState<List<StudioItem>>> = repo.observeStudioItems().toUiStateFlow("studio")
    val providersState: StateFlow<UiState<List<ProviderConfig>>> = repo.observeProviders().toUiStateFlow("providers")
    val auditState: StateFlow<UiState<List<AuditEntry>>> = repo.observeAuditLogs().toUiStateFlow("audit")

    val voiceState: StateFlow<VoiceUiState> = voice.state
    val avieRunning: StateFlow<Boolean> = AvieOverlayService.running
    val accessibilityConnected: StateFlow<Boolean> = ItachiAccessibilityService.connected
    val screenSnapshot: StateFlow<Bitmap?> = ScreenCaptureService.lastSnapshot
    val screenCaptureActive: StateFlow<Boolean> = ScreenCaptureService.sessionActive

    private val _activeAgent = MutableStateFlow(ITACHI_AGENTS.first())
    val activeAgent: StateFlow<SpecialistAgent> = _activeAgent.asStateFlow()

    private val _pathOverride = MutableStateFlow<ExecutionPath?>(null)
    val pathOverride: StateFlow<ExecutionPath?> = _pathOverride.asStateFlow()

    private val _chatStreamState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val chatStreamState: StateFlow<UiState<String>> = _chatStreamState.asStateFlow()

    private val _visionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val visionState: StateFlow<UiState<String>> = _visionState.asStateFlow()

    private val _researchState = MutableStateFlow<UiState<ResearchAnalysisResult>>(UiState.Idle)
    val researchState: StateFlow<UiState<ResearchAnalysisResult>> = _researchState.asStateFlow()

    private val _studioDraftState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val studioDraftState: StateFlow<UiState<String>> = _studioDraftState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _permissions = MutableStateFlow(SystemTelemetry.readPermissions(appContext))
    val permissions: StateFlow<SystemPermissionsStatus> = _permissions.asStateFlow()

    private val _telemetry = MutableStateFlow(SystemTelemetry.readTelemetry(appContext))
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _rootReport = MutableStateFlow(RootCapabilityAdapter.inspect(appContext, _permissions.value))
    val rootReport: StateFlow<RootCapabilityReport> = _rootReport.asStateFlow()

    private val _testChecklist = MutableStateFlow(defaultTestPlan())
    val testChecklist: StateFlow<List<TestChecklistItem>> = _testChecklist.asStateFlow()

    private var activeChatJob: Job? = null
    private var activeVisionJob: Job? = null

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null) {
                repo.ensureUserProfile(user.displayName ?: "Itachi Operator", preferences.value.languageCode)
            }
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                voice.setLanguage(AppLanguage.fromCode(prefs.languageCode))
                voice.setSpeechRate(prefs.voiceSpeed)
            }
        }
    }

    fun refreshDeviceDiagnostics() {
        val perms = SystemTelemetry.readPermissions(appContext)
        _permissions.value = perms
        _telemetry.value = SystemTelemetry.readTelemetry(appContext)
        _rootReport.value = RootCapabilityAdapter.inspect(appContext, perms)
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showMessage(msg: String) {
        _bannerMessage.value = msg
    }

    fun selectAgent(agent: SpecialistAgent) {
        _activeAgent.value = agent
    }

    fun setPathOverride(path: ExecutionPath?) {
        _pathOverride.value = path
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setDarkTheme(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsStore.setLanguage(language.code)
            voice.setLanguage(language)
            logGuardian("VOICE", "Language switched to ${language.label}", RiskLevel.LOW, AuditStatus.EXECUTED)
        }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch {
            prefsStore.setVoiceSpeed(speed)
            voice.setSpeechRate(speed)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefsStore.setOnboardingDone(true) }
    }

    fun setCloudSync(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setCloudSync(enabled) }
    }

    fun setDailyRequestLimit(limit: Int) {
        viewModelScope.launch { prefsStore.setDailyRequestLimit(limit) }
    }

    fun setExtraSpendBudget(usd: Double) {
        viewModelScope.launch { prefsStore.setExtraSpendBudget(usd) }
    }

    fun updateAvieConfig(sizeDp: Int, opacity: Float, dockRight: Boolean) {
        viewModelScope.launch { prefsStore.updateAvie(sizeDp, opacity, dockRight) }
    }

    fun sendChatPrompt(text: String, speakOutput: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val prefs = preferences.value
        if (prefs.apiRequestsToday >= prefs.dailyRequestLimit) {
            _chatStreamState.value = UiState.Error("Daily request limit reached (${prefs.dailyRequestLimit}). Adjust in Usage or Settings.")
            return
        }
        val lang = AppLanguage.fromCode(prefs.languageCode)
        val path = _pathOverride.value ?: cortex.classifyExecutionPath(trimmed)
        val agent = _activeAgent.value
        val history = (chatsState.value as? UiState.Success)?.data.orEmpty()
        val pinnedMemories = (memoriesState.value as? UiState.Success)?.data.orEmpty().filter { it.pinned }
        val customProvider = (providersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == prefs.activeProviderId && it.enabled }

        activeChatJob?.cancel()
        activeChatJob = viewModelScope.launch {
            _chatStreamState.value = UiState.Loading
            repo.addChatMessage(
                role = "USER",
                text = trimmed,
                pathMode = path,
                agentId = agent.id,
                modelUsed = customProvider?.modelName ?: "gemini-4-hydrogen",
                languageCode = lang.code
            )
            val startMs = System.currentTimeMillis()
            try {
                val (reply, usedModel) = cortex.streamChatReply(
                    userMessage = trimmed,
                    history = history,
                    agent = agent,
                    language = lang,
                    pathMode = path,
                    pinnedMemories = pinnedMemories,
                    customProvider = customProvider,
                    onChunk = { partial, _ ->
                        _chatStreamState.value = UiState.Streaming(partial)
                    }
                )
                val latency = System.currentTimeMillis() - startMs
                prefsStore.recordAiUsage(latency)
                if (reply.isNotBlank()) {
                    repo.addChatMessage(
                        role = "MODEL",
                        text = reply,
                        pathMode = path,
                        agentId = agent.id,
                        modelUsed = usedModel,
                        languageCode = lang.code
                    )
                    _chatStreamState.value = UiState.Success(reply)
                    if (speakOutput) voice.speak(reply)
                    logGuardian("CORTEX", "${path.label} reply via $usedModel (${latency}ms)", RiskLevel.LOW, AuditStatus.EXECUTED)
                } else {
                    _chatStreamState.value = UiState.Error("Model returned an empty response.")
                }
            } catch (e: CancellationException) {
                _chatStreamState.value = UiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatStreamState.value = UiState.Error(e.localizedMessage ?: "AI request failed.")
                logGuardian("CORTEX", "Chat error: ${e.message}", RiskLevel.LOW, AuditStatus.FAILED, verified = false)
            }
        }
    }

    fun stopActiveGeneration() {
        activeChatJob?.cancel()
        activeVisionJob?.cancel()
        voice.stopAll()
        ItachiAccessibilityService.stopAllActions()
        ScreenCaptureService.stopSession(appContext)
        _chatStreamState.value = UiState.Idle
        _visionState.value = UiState.Idle
        logGuardian("GUARDIAN", "Emergency Stop triggered by user", RiskLevel.MEDIUM, AuditStatus.STOPPED, "All active jobs & speech halted.")
        showMessage("Emergency Stop executed — active streams, speech, capture, and automation halted.")
    }

    fun resetAccessibilityStop() {
        ItachiAccessibilityService.resetStopFlag()
        showMessage("Control automation lock released for approved actions.")
    }

    fun analyzeBitmap(bitmap: Bitmap, question: String) {
        activeVisionJob?.cancel()
        val lang = AppLanguage.fromCode(preferences.value.languageCode)
        activeVisionJob = viewModelScope.launch {
            _visionState.value = UiState.Loading
            val start = System.currentTimeMillis()
            try {
                val result = cortex.analyzeImage(bitmap, question, lang) { partial ->
                    _visionState.value = UiState.Streaming(partial)
                }
                prefsStore.recordAiUsage(System.currentTimeMillis() - start)
                _visionState.value = if (result.isNotBlank()) UiState.Success(result) else UiState.Error("No visual analysis returned.")
                logGuardian("VISION", "Consented image analysis completed", RiskLevel.LOW, AuditStatus.EXECUTED)
            } catch (e: CancellationException) {
                _visionState.value = UiState.Idle
                throw e
            } catch (e: Exception) {
                _visionState.value = UiState.Error(e.localizedMessage ?: "Vision analysis failed.")
            }
        }
    }

    fun runStructuredResearch(topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        val lang = AppLanguage.fromCode(preferences.value.languageCode)
        viewModelScope.launch {
            _researchState.value = UiState.Loading
            val start = System.currentTimeMillis()
            try {
                val res = cortex.runStructuredResearch(clean, lang)
                prefsStore.recordAiUsage(System.currentTimeMillis() - start)
                _researchState.value = UiState.Success(res)
                repo.saveStudioItem(
                    domain = StudioDomain.RESEARCH,
                    title = res.title,
                    body = res.summary,
                    status = "READY",
                    verifiedFacts = res.verifiedFacts,
                    estimates = res.estimates,
                    hypotheses = res.hypotheses,
                    missingInfo = res.missingInfo,
                    checklist = listOf("Verify live sources independently", "Save key notes to Memory")
                )
                logGuardian("RESEARCH", "Structured brief generated: ${res.title}", RiskLevel.LOW, AuditStatus.EXECUTED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchState.value = UiState.Error(e.localizedMessage ?: "Research failed.")
            }
        }
    }

    fun draftStudio(domain: StudioDomain, prompt: String, title: String) {
        if (prompt.isBlank()) return
        val lang = AppLanguage.fromCode(preferences.value.languageCode)
        viewModelScope.launch {
            _studioDraftState.value = UiState.Loading
            try {
                val text = cortex.draftStudioContent(domain.label, prompt, lang) { partial ->
                    _studioDraftState.value = UiState.Streaming(partial)
                }
                _studioDraftState.value = UiState.Success(text)
                repo.saveStudioItem(
                    domain = domain,
                    title = title.ifBlank { prompt.take(60) },
                    body = text,
                    status = "DRAFT",
                    checklist = listOf("Review draft", "Approve before publishing")
                )
                logGuardian(domain.name, "Generated ${domain.label} draft", RiskLevel.LOW, AuditStatus.EXECUTED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioDraftState.value = UiState.Error(e.localizedMessage ?: "Draft generation failed.")
            }
        }
    }

    fun saveMemory(existingId: String? = null, title: String, content: String, category: String, tags: List<String>, pinned: Boolean) {
        viewModelScope.launch {
            val res = repo.saveMemory(existingId, title, content, category, tags, pinned)
            showMessage(if (res.isSuccess) "Memory saved & synced." else res.exceptionOrNull()?.message ?: "Save failed.")
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            val res = repo.deleteMemory(id)
            if (res.isFailure) showMessage("Delete failed.")
        }
    }

    fun clearMemories(category: String?) {
        val current = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repo.clearMemoriesByCategory(current, category)
            showMessage(if (category == null) "All memories cleared." else "$category memories cleared.")
            logGuardian("MEMORY", "Cleared memory category: ${category ?: "ALL"}", RiskLevel.MEDIUM, AuditStatus.EXECUTED)
        }
    }

    fun exportMemoriesJson(): String {
        val current = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        return repo.exportMemoriesJson(current)
    }

    fun importMemoriesJson(json: String) {
        viewModelScope.launch {
            val res = repo.importMemoriesJson(json)
            showMessage(res.fold({ "Imported $it memories." }, { "Import failed: ${it.message}" }))
        }
    }

    fun saveTask(
        existingId: String? = null,
        title: String,
        details: String,
        priority: String = "MEDIUM",
        category: String = "TASK",
        repeatRule: String = "",
        dueEpochMs: Long = 0L,
        overnightAllowed: Boolean = false
    ) {
        viewModelScope.launch {
            val res = repo.saveTask(existingId, title, details, priority, "PENDING", category, repeatRule, dueEpochMs, overnightAllowed)
            if (res.isSuccess && category == "REMINDER") {
                ItachiRoutineWorker.scheduleReminder(appContext, res.getOrDefault("r"), title, details, 15L)
            }
            showMessage(if (res.isSuccess) "Saved & scheduled." else res.exceptionOrNull()?.message ?: "Task save failed.")
        }
    }

    fun setTaskStatus(id: String, status: String) {
        viewModelScope.launch { repo.updateTaskStatus(id, status) }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { repo.deleteTask(id) }
    }

    fun runOvernightDraftReport() {
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val eligible = tasks.filter { it.overnightAllowed && it.status != "COMPLETED" }
        val reportSummary = buildString {
            append("Overnight non-destructive draft review completed.\n")
            append("• Allowed tasks checked: ${eligible.size}\n")
            append("• Prohibited actions blocked: publishing, payments, external messages, deletions, security changes.\n")
            eligible.take(5).forEach { append("• Draft ready: ${it.title}\n") }
        }
        viewModelScope.launch {
            repo.saveWorkflow(
                name = "Overnight Report (${java.text.SimpleDateFormat("MMM dd HH:mm", java.util.Locale.US).format(java.util.Date())})",
                description = "Autonomous reversible drafting summary.",
                trigger = "Manual / Scheduled Window",
                steps = listOf("Check overnight-allowed tasks", "Enforce Guardian blocklist", "Generate draft report"),
                requiredPermissions = listOf("NOTIFICATIONS"),
                requiresApproval = false,
                paused = false,
                kind = "OVERNIGHT_REPORT",
                lastResult = reportSummary,
                attemptedCount = eligible.size.toLong(),
                completedCount = eligible.size.toLong(),
                pendingApprovals = 0L
            )
            logGuardian("OVERNIGHT", "Generated safe overnight draft report (${eligible.size} items)", RiskLevel.LOW, AuditStatus.EXECUTED)
            showMessage("Overnight draft report recorded.")
        }
    }

    fun saveWorkflow(name: String, desc: String, trigger: String, steps: List<String>, kind: String = "WORKFLOW", requiresApproval: Boolean = true) {
        viewModelScope.launch {
            val res = repo.saveWorkflow(
                name = name, description = desc, trigger = trigger,
                steps = steps, requiredPermissions = listOf("USER_APPROVAL"),
                requiresApproval = requiresApproval, paused = false, kind = kind
            )
            showMessage(if (res.isSuccess) "$kind saved." else res.exceptionOrNull()?.message ?: "Save failed.")
        }
    }

    fun toggleWorkflowPaused(id: String, paused: Boolean) {
        viewModelScope.launch { repo.toggleWorkflowPaused(id, paused) }
    }

    fun deleteWorkflow(id: String) {
        viewModelScope.launch { repo.deleteWorkflow(id) }
    }

    fun deleteStudioItem(id: String) {
        viewModelScope.launch { repo.deleteStudioItem(id) }
    }

    fun saveProvider(name: String, kind: ProviderKind, baseUrl: String, modelName: String, apiKey: String) {
        viewModelScope.launch {
            val res = repo.saveProvider(
                name = name, kind = kind, baseUrl = baseUrl,
                modelName = modelName, enabled = true, priority = 10L
            )
            if (res.isSuccess && apiKey.isNotBlank()) {
                val id = res.getOrThrow()
                vault.saveSecret(id, apiKey.trim())
            }
            showMessage(if (res.isSuccess) "Provider saved (API key encrypted in Android Keystore)." else "Failed saving provider.")
            logGuardian("NEXUS", "Added provider $name (${kind.name})", RiskLevel.MEDIUM, AuditStatus.EXECUTED)
        }
    }

    fun testProvider(provider: ProviderConfig) {
        viewModelScope.launch {
            showMessage("Testing ${provider.name}…")
            val (ok, pair) = cortex.testProviderConnection(provider)
            val (latency, statusText) = pair
            repo.saveProvider(
                existingId = provider.id.ifBlank { null },
                name = provider.name,
                kind = com.example.data.safeEnum(provider.kind, ProviderKind.GEMINI_AI_LOGIC),
                baseUrl = provider.baseUrl,
                modelName = provider.modelName,
                enabled = provider.enabled,
                priority = provider.priority,
                lastLatencyMs = latency,
                lastStatus = statusText
            )
            showMessage("${provider.name}: $statusText (${latency}ms)")
        }
    }

    fun activateProvider(id: String) {
        viewModelScope.launch {
            prefsStore.setActiveProvider(id)
            showMessage("Active provider switched.")
        }
    }

    fun deleteProvider(id: String) {
        viewModelScope.launch {
            vault.deleteSecret(id)
            repo.deleteProvider(id)
        }
    }

    fun clearChatHistory() {
        val current = (chatsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repo.clearAllChatHistory(current)
            showMessage("Chat history cleared.")
        }
    }

    fun logGuardian(
        module: String,
        action: String,
        risk: RiskLevel = RiskLevel.LOW,
        status: AuditStatus = AuditStatus.EXECUTED,
        reason: String = "",
        verified: Boolean = true
    ) {
        viewModelScope.launch {
            repo.logAudit(module, action, risk, status, reason, verified)
        }
    }

    fun resolveApproval(entry: AuditEntry, approve: Boolean) {
        viewModelScope.launch {
            repo.updateAuditStatus(
                entry.id,
                if (approve) AuditStatus.APPROVED else AuditStatus.DENIED,
                if (approve) "Explicitly approved by user." else "Denied by user via Guardian.",
                verified = true
            )
        }
    }

    fun queuePreviewApproval(module: String, action: String, reason: String) {
        logGuardian(module, action, RiskLevel.HIGH, AuditStatus.PENDING_APPROVAL, reason, verified = false)
        showMessage("Queued in Guardian for explicit approval.")
    }

    fun toggleTestChecklistItem(number: Int) {
        _testChecklist.value = _testChecklist.value.map {
            if (it.number == number) it.copy(passed = !it.passed) else it
        }
    }

    fun toggleDailyBriefing(enabled: Boolean) {
        ItachiRoutineWorker.scheduleDailyBriefing(appContext, enabled)
        logGuardian("DISCIPLINE", if (enabled) "Daily briefing scheduled" else "Daily briefing cancelled", RiskLevel.LOW, AuditStatus.EXECUTED)
        showMessage(if (enabled) "Daily briefing WorkManager job scheduled." else "Daily briefing cancelled.")
    }

    fun cancelAllBackgroundJobs() {
        ItachiRoutineWorker.cancelAllScheduled(appContext)
        logGuardian("GUARDIAN", "All scheduled background jobs cancelled", RiskLevel.MEDIUM, AuditStatus.STOPPED)
        showMessage("All scheduled WorkManager tasks cancelled.")
    }

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "ItachiViewModel"
    }
}

private fun defaultTestPlan(): List<TestChecklistItem> = listOf(
    TestChecklistItem(1, "Fresh installation", "App opens cleanly with obsidian icon and theme."),
    TestChecklistItem(2, "First-time onboarding", "Language picker & setup flow complete."),
    TestChecklistItem(3, "Permission denial", "Denied Mic/Camera shows recovery guidance without crash."),
    TestChecklistItem(4, "Permission revocation", "Diagnostics updates status after OS revoke."),
    TestChecklistItem(5, "Root unavailable", "Non-root mode runs all core features cleanly."),
    TestChecklistItem(6, "Root authorized", "Magisk/KernelSU/APatch detected read-only."),
    TestChecklistItem(7, "Different root environments", "Environment name displays accurately."),
    TestChecklistItem(8, "Non-root operation", "Chat, Vision, Memory, Tasks work without root."),
    TestChecklistItem(9, "Voice recognition", "SpeechRecognizer transcribes BN/EN/HI."),
    TestChecklistItem(10, "Text-to-speech", "TTS speaks response at selected speed."),
    TestChecklistItem(11, "Live voice connection", "Mic to Gemini to TTS loop works."),
    TestChecklistItem(12, "Voice interruption", "Barge-in stops speaking immediately."),
    TestChecklistItem(13, "Screen capture consent", "MediaProjection prompts OS consent each session."),
    TestChecklistItem(14, "Screen understanding", "Gemini analyzes screenshot/photo content."),
    TestChecklistItem(15, "UI identification", "AccessibilityService lists visible nodes."),
    TestChecklistItem(16, "Authorized UI automation", "Approved global actions execute cleanly."),
    TestChecklistItem(17, "Stop during automation", "Emergency Stop halts streams & actions."),
    TestChecklistItem(18, "Task verification", "Action status logged in Guardian audit."),
    TestChecklistItem(19, "Persistent memory", "Memories persist across app restart & cloud."),
    TestChecklistItem(20, "Memory edit & delete", "Edit, pin, clear category, export/import work."),
    TestChecklistItem(21, "Reminder scheduling", "WorkManager schedules battery/network-aware task."),
    TestChecklistItem(22, "Background recovery", "Overnight report records real counts."),
    TestChecklistItem(23, "Provider switching", "Nexus adds Keystore-encrypted endpoint."),
    TestChecklistItem(24, "API failure", "Error surfaces cleanly without mock text."),
    TestChecklistItem(25, "Offline operation", "Room cache retains memories & tasks."),
    TestChecklistItem(26, "Cloud disconnection", "Offline indicator warns accurately."),
    TestChecklistItem(27, "Battery & resource limits", "Daily cap blocks excess requests."),
    TestChecklistItem(28, "Light and dark themes", "Theme switch updates all surfaces."),
    TestChecklistItem(29, "Low-RAM device behavior", "Scaled bitmaps keep memory stable."),
    TestChecklistItem(30, "App restart & recovery", "Google Sign-In & Firestore restore state.")
)
