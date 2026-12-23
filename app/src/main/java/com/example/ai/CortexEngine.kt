package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AppLanguage
import com.example.core.KeystoreVault
import com.example.core.stringsFor
import com.example.data.ChatMessage
import com.example.data.ExecutionPath
import com.example.data.MemoryItem
import com.example.data.ProviderConfig
import com.example.data.ProviderKind
import com.example.data.ResearchAnalysisResult
import com.example.data.SpecialistAgent
import com.example.data.safeEnum
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "CortexEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class CortexEngine(private val vault: KeystoreVault) {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstructionText?.let { content { text(it) } }
    )

    private val researchSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise research report title"),
            "summary" to Schema.string(description = "Executive summary of the topic"),
            "verifiedFacts" to Schema.string(description = "Only established facts without speculation"),
            "estimates" to Schema.string(description = "Reasoned estimates clearly labeled as estimates"),
            "hypotheses" to Schema.string(description = "Plausible hypotheses requiring further verification"),
            "missingInfo" to Schema.string(description = "What information is unknown or needs live verification")
        )
    )

    private fun researchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = researchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryResearchModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = researchConfig(ThinkingLevel.LOW))
    }

    private val fallbackResearchModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = researchConfig(ThinkingLevel.MINIMAL))
    }

    private val visionPrimaryModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val visionFallbackModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    fun classifyExecutionPath(prompt: String): ExecutionPath {
        val lower = prompt.lowercase()
        val deepMarkers = listOf(
            "plan", "architect", "research", "compare", "report", "analyze", "debug",
            "workflow", "script", "strategy", "roadmap", "checklist", "step by step",
            "পরিকল্পনা", "গবেষণা", "বিশ্লেষণ", "তুলনা", "স্ক্রিপ্ট", "रिपोर्ट", "योजना", "विश्लेषण"
        )
        return if (prompt.length > 140 || deepMarkers.any { it in lower }) {
            ExecutionPath.DEEP
        } else {
            ExecutionPath.FAST
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    suspend fun streamChatReply(
        userMessage: String,
        history: List<ChatMessage>,
        agent: SpecialistAgent,
        language: AppLanguage,
        pathMode: ExecutionPath,
        pinnedMemories: List<MemoryItem>,
        customProvider: ProviderConfig? = null,
        onChunk: (partial: String, modelUsed: String) -> Unit
    ): Pair<String, String> {
        val memoryBlock = if (pinnedMemories.isEmpty()) "" else {
            "\n\nUser-approved persistent memory:\n" + pinnedMemories.take(6)
                .joinToString("\n") { "- ${it.title}: ${it.content.take(260)}" }
        }
        val sysPrompt = buildString {
            append(agent.systemPrompt)
            append("\nExecution mode: ${pathMode.label}.")
            append("\n${stringsFor(language).langInstruction}")
            append("\nNever claim you executed an Android action unless explicitly confirmed by the tool layer.")
            append(memoryBlock)
        }

        // Route to user-configured OpenAI-compatible/OpenRouter/Local endpoint ONLY when explicitly active.
        if (customProvider != null && customProvider.enabled &&
            safeEnum(customProvider.kind, ProviderKind.GEMINI_AI_LOGIC) in listOf(
                ProviderKind.OPENAI_COMPAT, ProviderKind.OPENROUTER, ProviderKind.LOCAL_OLLAMA
            )
        ) {
            val reply = callOpenAiCompatible(customProvider, sysPrompt, userMessage, history)
            onChunk(reply, customProvider.modelName)
            return reply to customProvider.modelName
        }

        val primary = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysPrompt)
        val fallback = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysPrompt)
        val formattedHistory: List<Content> = history.takeLast(12).map { msg ->
            content(if (msg.role == "MODEL") "model" else "user") { text(msg.text) }
        }

        return runWithFallback(primary, fallback) { model, usedName ->
            val chat = model.startChat(history = formattedHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString(), usedName)
                }
            }
            sb.toString() to usedName
        }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        question: String,
        language: AppLanguage,
        onChunk: (String) -> Unit
    ): String {
        val scaled = scaleBitmapSafely(bitmap, maxSide = 1280)
        val promptText = buildString {
            append("You are VISION, the visual & UI inspection module of Project Itachi Mobile.\n")
            append("Analyze this screen or photo carefully. Identify: (1) Visible text/OCR summary, (2) Key buttons/menus/UI elements, (3) Step-by-step guidance answering the user, (4) Any safety/confirmation warnings before consequential actions.\n")
            append(stringsFor(language).langInstruction)
            append("\nUser request: ${question.ifBlank { "Describe what is visible and highlight key actionable controls." }}")
        }
        val input = content {
            image(scaled)
            text(promptText)
        }
        return runWithFallback(visionPrimaryModel, visionFallbackModel) { model, _ ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun runStructuredResearch(topic: String, language: AppLanguage): ResearchAnalysisResult {
        val prompt = buildString {
            append("Produce a structured analytical research brief on: \"$topic\".\n")
            append("Strictly separate verifiedFacts (known established facts only), estimates (labeled estimates), hypotheses (speculative ideas), and missingInfo (gaps that require live web verification or user input).\n")
            append("Never invent URLs, fake citations, or unverified current statistics.\n")
            append(stringsFor(language).langInstruction)
        }
        val jsonText = runWithFallback(primaryResearchModel, fallbackResearchModel) { model, _ ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val obj = JSONObject(jsonText)
        return ResearchAnalysisResult(
            title = obj.optString("title", topic).ifBlank { topic },
            summary = obj.optString("summary", ""),
            verifiedFacts = obj.optString("verifiedFacts", ""),
            estimates = obj.optString("estimates", ""),
            hypotheses = obj.optString("hypotheses", ""),
            missingInfo = obj.optString("missingInfo", "")
        )
    }

    suspend fun draftStudioContent(
        domainLabel: String,
        prompt: String,
        language: AppLanguage,
        onChunk: (String) -> Unit
    ): String {
        val sys = "You are Itachi $domainLabel Studio. Produce practical, structured, ready-to-use output with clear headings and an actionable checklist. ${stringsFor(language).langInstruction}"
        val pModel = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fModel = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)
        return runWithFallback(pModel, fModel) { model, _ ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun testProviderConnection(provider: ProviderConfig): Pair<Boolean, Pair<Long, String>> =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val kind = safeEnum(provider.kind, ProviderKind.GEMINI_AI_LOGIC)
            if (kind == ProviderKind.GEMINI_AI_LOGIC) {
                return@withContext try {
                    val m = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                    val res = withTimeout(15_000L) { m.generateContent("Reply with OK") }
                    val elapsed = System.currentTimeMillis() - start
                    (!res.text.isNullOrBlank()) to (elapsed to "OK (Firebase AI Logic)")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false to ((System.currentTimeMillis() - start) to (e.localizedMessage ?: "Failed"))
                }
            }
            val url = provider.baseUrl.trim().trimEnd('/')
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return@withContext false to (0L to "Base URL must start with http:// or https://")
            }
            try {
                val reqBuilder = Request.Builder().url("$url/models").get()
                val key = vault.readSecret(provider.id)
                if (!key.isNullOrBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $key")
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    if (resp.isSuccessful) {
                        true to (elapsed to "HTTP ${resp.code} Reachable")
                    } else {
                        false to (elapsed to "HTTP ${resp.code}: ${resp.message}")
                    }
                }
            } catch (e: Exception) {
                false to ((System.currentTimeMillis() - start) to (e.localizedMessage ?: "Connection failed"))
            }
        }

    private suspend fun callOpenAiCompatible(
        provider: ProviderConfig,
        systemPrompt: String,
        userMessage: String,
        history: List<ChatMessage>
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = provider.baseUrl.trim().trimEnd('/')
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "Invalid provider URL."
        }
        val messagesArr = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(8).forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.role == "MODEL") "assistant" else "user")
                        .put("content", msg.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }
        val bodyJson = JSONObject()
            .put("model", provider.modelName)
            .put("messages", messagesArr)
            .toString()
        val reqBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
        val secret = vault.readSecret(provider.id)
        if (!secret.isNullOrBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $secret")
        }
        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Provider HTTP ${resp.code}: ${raw.take(200)}")
            }
            val parsed = JSONObject(raw)
            parsed.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private fun scaleBitmapSafely(source: Bitmap, maxSide: Int): Bitmap {
        val maxDim = maxOf(source.width, source.height)
        if (maxDim <= maxSide) return source
        val ratio = maxSide.toFloat() / maxDim.toFloat()
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }
}
