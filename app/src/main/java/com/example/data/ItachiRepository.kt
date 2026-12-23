package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ItachiRepository(
    private val db: FirebaseFirestore,
    private val localDb: ItachiDatabase
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = ItachiDatabase.getInstance(context.applicationContext)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing cloud sync.")

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { UUID.randomUUID().toString() }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        subcollection: String,
        clazz: Class<T>,
        orderByField: String = "updatedAt",
        descending: Boolean = true,
        limitCount: Long = 150L,
        onCache: (suspend (List<T>) -> Unit)? = null
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        val query = userDoc(uid).collection(subcollection)
            .orderBy(orderByField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
            .limit(limitCount)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val list = snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (onCache != null) onCache(list)
                    list
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(): Flow<List<MemoryItem>> = observeSubcollection(
        subcollection = "memories",
        clazz = MemoryItem::class.java,
        onCache = { items ->
            localDb.memoryDao().upsertAll(items.map {
                MemoryEntity(
                    id = it.id.ifBlank { UUID.randomUUID().toString() },
                    title = it.title,
                    content = it.content,
                    category = it.category,
                    tagsJoined = it.tags.joinToString(","),
                    pinned = it.pinned,
                    updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            })
        }
    )

    fun observeChats(): Flow<List<ChatMessage>> = observeSubcollection(
        subcollection = "chats",
        clazz = ChatMessage::class.java,
        orderByField = "createdAt",
        descending = false,
        limitCount = 200L
    )

    fun observeTasks(): Flow<List<TaskItem>> = observeSubcollection(
        subcollection = "tasks",
        clazz = TaskItem::class.java,
        onCache = { items ->
            localDb.taskDao().upsertAll(items.map {
                TaskEntity(
                    id = it.id.ifBlank { UUID.randomUUID().toString() },
                    title = it.title,
                    details = it.details,
                    priority = it.priority,
                    status = it.status,
                    category = it.category,
                    repeatRule = it.repeatRule,
                    dueEpochMs = it.dueEpochMs,
                    overnightAllowed = it.overnightAllowed,
                    lastResult = it.lastResult,
                    updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            })
        }
    )

    fun observeWorkflows(): Flow<List<WorkflowItem>> = observeSubcollection(
        subcollection = "workflows",
        clazz = WorkflowItem::class.java
    )

    fun observeStudioItems(): Flow<List<StudioItem>> = observeSubcollection(
        subcollection = "studio",
        clazz = StudioItem::class.java
    )

    fun observeProviders(): Flow<List<ProviderConfig>> = observeSubcollection(
        subcollection = "providers",
        clazz = ProviderConfig::class.java,
        orderByField = "priority",
        descending = false
    )

    fun observeAuditLogs(): Flow<List<AuditEntry>> = observeSubcollection(
        subcollection = "audit",
        clazz = AuditEntry::class.java,
        limitCount = 150L,
        onCache = { items ->
            localDb.auditDao().upsertAll(items.map {
                AuditEntity(
                    id = it.id.ifBlank { UUID.randomUUID().toString() },
                    module = it.module,
                    action = it.action,
                    riskLevel = it.riskLevel,
                    status = it.status,
                    reason = it.reason,
                    verified = it.verified,
                    updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            })
        }
    )

    suspend fun ensureUserProfile(displayName: String, preferredLanguage: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "displayName" to displayName.trim().take(80).ifBlank { "Itachi User" },
                        "preferredLanguage" to if (preferredLanguage in listOf("bn", "en", "hi")) preferredLanguage else "bn",
                        "cloudSyncEnabled" to true,
                        "dailyRequestLimit" to 200L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMemory(
        existingId: String? = null,
        title: String,
        content: String,
        category: String,
        tags: List<String>,
        pinned: Boolean
    ): Result<String> {
        val safeTitle = title.trim().take(160)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Title cannot be empty"))
        val safeContent = content.trim().take(8000)
        val safeTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(20)
        val safeCat = if (category in MemoryCategory.entries.map { it.name }) category else "NOTE"
        var path = "users/memories"
        return try {
            val uid = requireUserId()
            val id = sanitizeDocId(existingId ?: "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            val ref = userDoc(uid).collection("memories").document(id)
            path = ref.path
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCat,
                        "tags" to safeTags,
                        "pinned" to pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCat,
                        "tags" to safeTags,
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            localDb.memoryDao().upsert(
                MemoryEntity(id, safeTitle, safeContent, safeCat, safeTags.joinToString(","), pinned, System.currentTimeMillis())
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(id: String): Result<Unit> = deleteDoc("memories", id) {
        localDb.memoryDao().deleteById(id)
    }

    suspend fun addChatMessage(
        conversationId: String = "default",
        role: String,
        text: String,
        pathMode: ExecutionPath,
        agentId: String,
        modelUsed: String,
        languageCode: String
    ): Result<String> {
        var docPath = "users/chats"
        return try {
            val uid = requireUserId()
            val id = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val ref = userDoc(uid).collection("chats").document(id)
            docPath = ref.path
            ref.set(
                mapOf(
                    "conversationId" to conversationId.take(128).ifBlank { "default" },
                    "role" to if (role in listOf("USER", "MODEL", "SYSTEM")) role else "USER",
                    "text" to text.take(16000),
                    "path" to pathMode.wireName,
                    "agentId" to agentId.take(64).ifBlank { "cortex" },
                    "modelUsed" to modelUsed.take(120).ifBlank { "gemini-4-hydrogen" },
                    "language" to if (languageCode in listOf("bn", "en", "hi")) languageCode else "bn",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTask(
        existingId: String? = null,
        title: String,
        details: String,
        priority: String = "MEDIUM",
        status: String = "PENDING",
        category: String = "TASK",
        repeatRule: String = "",
        dueEpochMs: Long = 0L,
        overnightAllowed: Boolean = false,
        lastResult: String = ""
    ): Result<String> {
        val safeTitle = title.trim().take(200)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Task title cannot be empty"))
        var path = "users/tasks"
        return try {
            val uid = requireUserId()
            val id = sanitizeDocId(existingId ?: "tsk_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            val ref = userDoc(uid).collection("tasks").document(id)
            path = ref.path
            val safePriority = if (priority in TaskPriority.entries.map { it.name }) priority else "MEDIUM"
            val safeStatus = if (status in TaskStatus.entries.map { it.name }) status else "PENDING"
            val safeCat = if (category in TaskCategory.entries.map { it.name }) category else "TASK"
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "title" to safeTitle,
                        "details" to details.trim().take(4000),
                        "priority" to safePriority,
                        "status" to safeStatus,
                        "category" to safeCat,
                        "repeatRule" to repeatRule.trim().take(120),
                        "dueEpochMs" to dueEpochMs.coerceAtLeast(0L),
                        "overnightAllowed" to overnightAllowed,
                        "lastResult" to lastResult.trim().take(2000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to safeTitle,
                        "details" to details.trim().take(4000),
                        "priority" to safePriority,
                        "status" to safeStatus,
                        "category" to safeCat,
                        "repeatRule" to repeatRule.trim().take(120),
                        "dueEpochMs" to dueEpochMs.coerceAtLeast(0L),
                        "overnightAllowed" to overnightAllowed,
                        "lastResult" to lastResult.trim().take(2000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(id: String, status: String, lastResult: String? = null): Result<Unit> {
        var path = "users/tasks/$id"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tasks").document(sanitizeDocId(id))
            path = ref.path
            val map = mutableMapOf<String, Any>(
                "status" to if (status in TaskStatus.entries.map { it.name }) status else "PENDING",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (lastResult != null) map["lastResult"] = lastResult.take(2000)
            ref.update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(id: String): Result<Unit> = deleteDoc("tasks", id) {
        localDb.taskDao().deleteById(id)
    }

    suspend fun saveWorkflow(
        existingId: String? = null,
        name: String,
        description: String,
        trigger: String,
        steps: List<String>,
        requiredPermissions: List<String>,
        requiresApproval: Boolean,
        paused: Boolean,
        kind: String = "WORKFLOW",
        lastResult: String = "",
        attemptedCount: Long = 0L,
        completedCount: Long = 0L,
        pendingApprovals: Long = 0L
    ): Result<String> {
        val safeName = name.trim().take(160)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Name required"))
        var path = "users/workflows"
        return try {
            val uid = requireUserId()
            val id = sanitizeDocId(existingId ?: "wf_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            val ref = userDoc(uid).collection("workflows").document(id)
            path = ref.path
            val safeSteps = steps.map { it.trim().take(180) }.filter { it.isNotEmpty() }.take(30)
            val safePerms = requiredPermissions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20)
            val safeKind = if (kind in WorkflowKind.entries.map { it.name }) kind else "WORKFLOW"
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "name" to safeName,
                        "description" to description.trim().take(2000),
                        "trigger" to trigger.trim().take(200),
                        "steps" to safeSteps,
                        "requiredPermissions" to safePerms,
                        "requiresApproval" to requiresApproval,
                        "paused" to paused,
                        "kind" to safeKind,
                        "lastResult" to lastResult.trim().take(4000),
                        "attemptedCount" to attemptedCount.coerceIn(0L, 100000L),
                        "completedCount" to completedCount.coerceIn(0L, 100000L),
                        "pendingApprovals" to pendingApprovals.coerceIn(0L, 100000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to safeName,
                        "description" to description.trim().take(2000),
                        "trigger" to trigger.trim().take(200),
                        "steps" to safeSteps,
                        "requiredPermissions" to safePerms,
                        "requiresApproval" to requiresApproval,
                        "paused" to paused,
                        "lastResult" to lastResult.trim().take(4000),
                        "attemptedCount" to attemptedCount.coerceIn(0L, 100000L),
                        "completedCount" to completedCount.coerceIn(0L, 100000L),
                        "pendingApprovals" to pendingApprovals.coerceIn(0L, 100000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleWorkflowPaused(id: String, paused: Boolean): Result<Unit> {
        var path = "users/workflows/$id"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workflows").document(sanitizeDocId(id))
            path = ref.path
            ref.update(mapOf("paused" to paused, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkflow(id: String): Result<Unit> = deleteDoc("workflows", id)

    suspend fun saveStudioItem(
        existingId: String? = null,
        domain: StudioDomain,
        title: String,
        body: String,
        status: String = "DRAFT",
        verifiedFacts: String = "",
        estimates: String = "",
        hypotheses: String = "",
        missingInfo: String = "",
        checklist: List<String> = emptyList()
    ): Result<String> {
        val safeTitle = title.trim().take(200)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Title required"))
        var path = "users/studio"
        return try {
            val uid = requireUserId()
            val id = sanitizeDocId(existingId ?: "st_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            val ref = userDoc(uid).collection("studio").document(id)
            path = ref.path
            val safeStatus = if (status in StudioStatus.entries.map { it.name }) status else "DRAFT"
            val safeChecklist = checklist.map { it.trim().take(180) }.filter { it.isNotEmpty() }.take(40)
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "domain" to domain.name,
                        "title" to safeTitle,
                        "body" to body.trim().take(12000),
                        "status" to safeStatus,
                        "verifiedFacts" to verifiedFacts.trim().take(4000),
                        "estimates" to estimates.trim().take(4000),
                        "hypotheses" to hypotheses.trim().take(4000),
                        "missingInfo" to missingInfo.trim().take(4000),
                        "checklist" to safeChecklist,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to safeTitle,
                        "body" to body.trim().take(12000),
                        "status" to safeStatus,
                        "verifiedFacts" to verifiedFacts.trim().take(4000),
                        "estimates" to estimates.trim().take(4000),
                        "hypotheses" to hypotheses.trim().take(4000),
                        "missingInfo" to missingInfo.trim().take(4000),
                        "checklist" to safeChecklist,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudioItem(id: String): Result<Unit> = deleteDoc("studio", id)

    suspend fun saveProvider(
        existingId: String? = null,
        name: String,
        kind: ProviderKind,
        baseUrl: String,
        modelName: String,
        enabled: Boolean,
        priority: Long = 10L,
        lastLatencyMs: Long = 0L,
        lastStatus: String = "CONFIGURED"
    ): Result<String> {
        val safeName = name.trim().take(100)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Provider name required"))
        var path = "users/providers"
        return try {
            val uid = requireUserId()
            val id = sanitizeDocId(existingId ?: "prv_${UUID.randomUUID().toString().replace("-", "").take(12)}")
            val ref = userDoc(uid).collection("providers").document(id)
            path = ref.path
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "name" to safeName,
                        "kind" to kind.name,
                        "baseUrl" to baseUrl.trim().take(400),
                        "modelName" to modelName.trim().take(120).ifBlank { kind.defaultModel },
                        "enabled" to enabled,
                        "priority" to priority.coerceIn(0L, 100L),
                        "lastLatencyMs" to lastLatencyMs.coerceIn(0L, 600000L),
                        "lastStatus" to lastStatus.take(200),
                        "requiresPaidWarning" to kind.paidWarning,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to safeName,
                        "baseUrl" to baseUrl.trim().take(400),
                        "modelName" to modelName.trim().take(120).ifBlank { kind.defaultModel },
                        "enabled" to enabled,
                        "priority" to priority.coerceIn(0L, 100L),
                        "lastLatencyMs" to lastLatencyMs.coerceIn(0L, 600000L),
                        "lastStatus" to lastStatus.take(200),
                        "requiresPaidWarning" to kind.paidWarning,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProvider(id: String): Result<Unit> = deleteDoc("providers", id)

    suspend fun logAudit(
        module: String,
        action: String,
        riskLevel: RiskLevel = RiskLevel.LOW,
        status: AuditStatus = AuditStatus.EXECUTED,
        reason: String = "",
        verified: Boolean = true
    ): Result<String> {
        var path = "users/audit"
        return try {
            val uid = requireUserId()
            val id = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val ref = userDoc(uid).collection("audit").document(id)
            path = ref.path
            ref.set(
                mapOf(
                    "module" to module.take(64).ifBlank { "GUARDIAN" },
                    "action" to action.take(240).ifBlank { "Action" },
                    "riskLevel" to riskLevel.name,
                    "status" to status.name,
                    "reason" to reason.take(1000),
                    "verified" to verified,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAuditStatus(id: String, status: AuditStatus, reason: String, verified: Boolean): Result<Unit> {
        var path = "users/audit/$id"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("audit").document(sanitizeDocId(id))
            path = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "reason" to reason.take(1000),
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllChatHistory(messages: List<ChatMessage>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("chats")
            messages.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { if (it.id.isNotBlank()) batch.delete(col.document(it.id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/chats")
            Result.failure(e)
        }
    }

    suspend fun clearMemoriesByCategory(memories: List<MemoryItem>, category: String?): Result<Unit> {
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("memories")
            val targets = if (category == null) memories else memories.filter { it.category == category }
            targets.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { if (it.id.isNotBlank()) batch.delete(col.document(it.id)) }
                batch.commit().await()
            }
            if (category == null) localDb.memoryDao().clearAll() else localDb.memoryDao().clearCategory(category)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/memories")
            Result.failure(e)
        }
    }

    fun exportMemoriesJson(memories: List<MemoryItem>): String {
        val arr = JSONArray()
        memories.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("title", m.title)
                    put("content", m.content)
                    put("category", m.category)
                    put("tags", JSONArray(m.tags))
                    put("pinned", m.pinned)
                }
            )
        }
        return JSONObject().apply {
            put("app", "Project Itachi Mobile v4.0")
            put("exportedAt", System.currentTimeMillis())
            put("memories", arr)
        }.toString(2)
    }

    suspend fun importMemoriesJson(rawJson: String): Result<Int> {
        return try {
            val root = JSONObject(rawJson)
            val arr = root.getJSONArray("memories")
            var imported = 0
            for (i in 0 until minOf(arr.length(), 100)) {
                val obj = arr.getJSONObject(i)
                val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).map { tagsArr.optString(it) }
                val res = saveMemory(
                    title = obj.optString("title", "Imported Note"),
                    content = obj.optString("content", ""),
                    category = obj.optString("category", "NOTE"),
                    tags = tags,
                    pinned = obj.optBoolean("pinned", false)
                )
                if (res.isSuccess) imported++
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(
        subcollection: String,
        id: String,
        onLocalDelete: (suspend () -> Unit)? = null
    ): Result<Unit> {
        var path = "users/$subcollection/$id"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection(subcollection).document(sanitizeDocId(id))
            path = ref.path
            ref.delete().await()
            if (onLocalDelete != null) onLocalDelete()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
