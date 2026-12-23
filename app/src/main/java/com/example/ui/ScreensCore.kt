package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.ExecutionPath
import com.example.data.ITACHI_AGENTS
import com.example.data.UiState
import com.example.platform.SystemTelemetry
import com.example.ui.theme.ItachiTokens
import java.util.Calendar
import kotlin.math.sin

@Composable
fun OnboardingScreen(
    vm: ItachiViewModel,
    onContinue: () -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val lang = AppLanguage.fromCode(prefs.languageCode)
    val strings = stringsFor(lang)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, ItachiTokens.colors.hairline, RoundedCornerShape(18.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.img_cortex_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC090A0D))))
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                StatusPill("V4.0 INITIALIZATION", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.height(6.dp))
                Text(strings.appTitle, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Text(strings.tagline, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCDD3E0))
            }
        }

        SectionLabel("Primary Voice & Chat Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { entry ->
                FilterChip(
                    selected = entry == lang,
                    onClick = { vm.setLanguage(entry) },
                    label = { Text("${entry.nativeLabel} (${entry.code.uppercase()})") },
                    modifier = Modifier.testTag("onboard_lang_${entry.code}")
                )
            }
        }

        TacticalCard {
            Text("12-Module Autonomous Architecture", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "CORTEX • MEMORY • VISION • CONTROL • AVIE • VOICE • DISCIPLINE • NEXUS • CLOUD • RESEARCH • PREDICT • GUARDIAN",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Non-Root first, optional Root detection, explicit Guardian approval before consequential actions, and $0.00 default extra spending limit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Button(
            onClick = {
                vm.completeOnboarding()
                onContinue()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_continue_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Configure Permissions & Launch")
        }
    }
}

@Composable
fun DashboardScreen(
    vm: ItachiViewModel,
    onNavigate: (String) -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val auditState by vm.auditState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val avieRunning by vm.avieRunning.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val lang = AppLanguage.fromCode(prefs.languageCode)
    val strings = stringsFor(lang)

    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 12 -> strings.greetingMorning
        hour < 17 -> strings.greetingAfternoon
        else -> strings.greetingEvening
    }
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val pendingTasks = tasks.filter { it.status != "COMPLETED" }
    val reminders = tasks.filter { it.category == "REMINDER" && it.status != "COMPLETED" }
    val memoriesCount = (memoriesState as? UiState.Success)?.data?.size ?: 0
    val recentAudit = (auditState as? UiState.Success)?.data.orEmpty().take(4)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Command Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, ItachiTokens.colors.hairline, RoundedCornerShape(18.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_cortex_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.65f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE6090A0D), Color(0x99090A0D), Color(0xCC090A0D))
                            )
                        )
                )
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(strings.aiOnline, ItachiTokens.colors.verified, ItachiTokens.colors.verifiedContainer)
                        StatusPill(
                            label = if (telemetry.networkOnline) telemetry.networkLabel else "OFFLINE",
                            color = if (telemetry.networkOnline) ItachiTokens.colors.fastPath else ItachiTokens.colors.warning,
                            containerColor = if (telemetry.networkOnline) ItachiTokens.colors.fastPathContainer else ItachiTokens.colors.warningContainer
                        )
                    }
                    Text(
                        text = "$greeting, Operator",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = "${strings.tagline} • ${lang.nativeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0D5E2)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("$memoriesCount MEM", MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primaryContainer, dot = false)
                            StatusPill("${pendingTasks.size} OPEN", ItachiTokens.colors.warning, ItachiTokens.colors.warningContainer, dot = false)
                        }
                        EmergencyStopChip(strings.emergencyStop, onStop = { vm.stopActiveGeneration() })
                    }
                }
            }
        }

        // Primary 4 Quick Actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Rounded.Mic,
                    title = strings.voiceShortcut,
                    subtitle = lang.nativeLabel,
                    accent = ItachiTokens.colors.fastPath,
                    onClick = { onNavigate(Routes.VOICE) },
                    modifier = Modifier.weight(1f).testTag("dash_voice_btn")
                )
                QuickActionTile(
                    icon = Icons.Rounded.CenterFocusStrong,
                    title = strings.visionShortcut,
                    subtitle = "OCR & UI Guide",
                    accent = ItachiTokens.colors.warning,
                    onClick = { onNavigate(Routes.VISION) },
                    modifier = Modifier.weight(1f).testTag("dash_vision_btn")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Rounded.Layers,
                    title = strings.avieShortcut,
                    subtitle = if (avieRunning) "Overlay Active" else "Configure Bubble",
                    accent = if (avieRunning) ItachiTokens.colors.verified else MaterialTheme.colorScheme.primary,
                    onClick = { onNavigate(Routes.AVIE) },
                    modifier = Modifier.weight(1f).testTag("dash_avie_btn")
                )
                QuickActionTile(
                    icon = Icons.Rounded.TouchApp,
                    title = "CONTROL",
                    subtitle = "Dry-Run & Intents",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigate(Routes.CONTROL) },
                    modifier = Modifier.weight(1f).testTag("dash_control_btn")
                )
            }
        }

        // Resource & Zero-Spend Budget Bar
        item {
            TacticalCard(onClick = { onNavigate(Routes.USAGE) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.resourceStatus, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${prefs.apiRequestsToday}/${prefs.dailyRequestLimit} req",
                        style = MaterialTheme.typography.labelMedium,
                        color = ItachiTokens.colors.fastPath
                    )
                }
                Spacer(Modifier.height(8.dp))
                val frac = (prefs.apiRequestsToday.toFloat() / prefs.dailyRequestLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (frac > 0.85f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = ItachiTokens.colors.hairline
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.approvedBudgetLabel, style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                    Text("BAT ${telemetry.batteryPercent}% • RAM ${telemetry.ramUsedMb}MB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 12-Module Grid Launchers
        item {
            SectionLabel(strings.modulesTitle)
            val entries = listOf(
                Triple("MEMORY", Icons.Rounded.Memory, Routes.MEMORY),
                Triple("AGENTS", Icons.Rounded.Psychology, Routes.AGENTS),
                Triple("TASKS", Icons.Rounded.TaskAlt, Routes.TASKS),
                Triple("SCHEDULE", Icons.Rounded.CalendarToday, Routes.SCHEDULE),
                Triple("RESEARCH", Icons.Rounded.Search, Routes.RESEARCH),
                Triple("CREATOR", Icons.Rounded.MovieCreation, Routes.CREATOR),
                Triple("DEV HUB", Icons.Rounded.Code, Routes.DEVELOPER),
                Triple("NEXUS", Icons.Rounded.Hub, Routes.NEXUS),
                Triple("MCP/SKILLS", Icons.Rounded.Extension, Routes.MCP_SKILLS),
                Triple("CLOUD", Icons.Rounded.CloudDone, Routes.CLOUD),
                Triple("ROOT/CAPS", Icons.Rounded.Terminal, Routes.ROOT_CAPS),
                Triple("GUARDIAN", Icons.Rounded.Shield, Routes.GUARDIAN)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.chunked(3).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (label, icon, route) ->
                            Surface(
                                onClick = { onNavigate(route) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ItachiTokens.colors.hairline),
                                modifier = Modifier.weight(1f).testTag("mod_$route")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Tasks & Reminders Snapshot
        item {
            SectionLabel(strings.activeTasks) {
                Text(
                    "View all",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onNavigate(Routes.TASKS) }.padding(6.dp)
                )
            }
            if (pendingTasks.isEmpty()) {
                TacticalCard(onClick = { onNavigate(Routes.TASKS) }) {
                    Text("No active tasks — tap to create a task, reminder, or overnight draft.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pendingTasks.take(3).forEach { task ->
                        TacticalCard(onClick = { onNavigate(Routes.TASKS) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusPill(task.priority, if (task.priority == "HIGH" || task.priority == "CRITICAL") MaterialTheme.colorScheme.primary else ItachiTokens.colors.fastPath, ItachiTokens.colors.surfaceElevated, dot = false)
                            }
                        }
                    }
                }
            }
            if (reminders.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("${strings.upcomingReminders}: ${reminders.size} scheduled", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.warning)
            }
        }

        // Recent Guardian Activity
        item {
            SectionLabel(strings.recentActivity) {
                Text(
                    "Audit Log",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onNavigate(Routes.HISTORY) }.padding(6.dp)
                )
            }
            if (recentAudit.isEmpty()) {
                TacticalCard { Text(strings.noDataYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentAudit.forEach { entry ->
                        TacticalCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${entry.module} • ${entry.action}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.status, style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                            }
                        }
                    }
                }
            }
        }

        // Footer quick links
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(Routes.SETTINGS) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Settings")
                }
                OutlinedButton(onClick = { onNavigate(Routes.ABOUT) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Diagnostics")
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    vm: ItachiViewModel,
    onOpenVoice: () -> Unit,
    onOpenAgents: () -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val chatsState by vm.chatsState.collectAsStateWithLifecycle()
    val streamState by vm.chatStreamState.collectAsStateWithLifecycle()
    val activeAgent by vm.activeAgent.collectAsStateWithLifecycle()
    val pathOverride by vm.pathOverride.collectAsStateWithLifecycle()
    val lang = AppLanguage.fromCode(prefs.languageCode)
    val strings = stringsFor(lang)
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages = (chatsState as? UiState.Success)?.data.orEmpty()
    val isBusy = streamState is UiState.Loading || streamState is UiState.Streaming

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "CORTEX Chat",
            subtitle = "${activeAgent.name} • ${lang.nativeLabel}",
            trailing = {
                Row {
                    IconButton(onClick = onOpenVoice, modifier = Modifier.testTag("chat_open_voice_btn")) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Live Voice", tint = ItachiTokens.colors.fastPath)
                    }
                    IconButton(onClick = { vm.clearChatHistory() }, modifier = Modifier.testTag("chat_clear_btn")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear History")
                    }
                }
            }
        )

        // Agent & Path Router Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = pathOverride == ExecutionPath.FAST,
                onClick = { vm.setPathOverride(if (pathOverride == ExecutionPath.FAST) null else ExecutionPath.FAST) },
                label = { Text(strings.fastPath) }
            )
            FilterChip(
                selected = pathOverride == ExecutionPath.DEEP,
                onClick = { vm.setPathOverride(if (pathOverride == ExecutionPath.DEEP) null else ExecutionPath.DEEP) },
                label = { Text(strings.deepPath) }
            )
            ITACHI_AGENTS.forEach { agent ->
                FilterChip(
                    selected = agent.id == activeAgent.id,
                    onClick = { vm.selectAgent(agent) },
                    label = { Text(agent.name.substringBefore(" ")) }
                )
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamState is UiState.Idle) {
                item {
                    EmptyModuleState(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "CORTEX Ready (${lang.nativeLabel})",
                        subtitle = "Choose Fast Path for quick commands or Deep Path for planning, research, and code."
                    )
                }
            }
            items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                val isUser = msg.role == "USER"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ItachiTokens.colors.hairline
                        ),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUser) "YOU" else "${msg.agentId.uppercase()} • ${msg.modelUsed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) MaterialTheme.colorScheme.primary else ItachiTokens.colors.fastPath
                                )
                                PathBadge(if (msg.path == "DEEP") ExecutionPath.DEEP else ExecutionPath.FAST)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            if (!isUser) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(onClick = { vm.voice.speak(msg.text) }) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = strings.speakReply, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        vm.saveMemory(
                                            title = msg.text.take(48),
                                            content = msg.text,
                                            category = "SUMMARY",
                                            tags = listOf("chat", msg.agentId),
                                            pinned = false
                                        )
                                    }) {
                                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = strings.saveMemory, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (streamState is UiState.Loading) {
                item {
                    TacticalCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Thinking via ${activeAgent.name}…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (streamState is UiState.Streaming) {
                item {
                    TacticalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) {
                        Text("STREAMING LIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text((streamState as UiState.Streaming).text + "▌", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (streamState is UiState.Error) {
                item {
                    TacticalCard(borderColor = MaterialTheme.colorScheme.error, backgroundColor = MaterialTheme.colorScheme.errorContainer) {
                        Text((streamState as UiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ItachiTokens.colors.hairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.chatPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).testTag("chat_input_field"),
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp)
                )
                if (isBusy) {
                    IconButton(
                        onClick = { vm.stopActiveGeneration() },
                        modifier = Modifier.testTag("chat_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = strings.stop, tint = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Button(
                        onClick = {
                            val txt = input
                            input = ""
                            vm.sendChatPrompt(txt)
                        },
                        enabled = input.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(50.dp).testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = strings.send)
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val streamState by vm.chatStreamState.collectAsStateWithLifecycle()
    val lang = AppLanguage.fromCode(prefs.languageCode)
    val strings = stringsFor(lang)
    var hasMic by remember { mutableStateOf(SystemTelemetry.readPermissions(context).micGranted) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMic = granted
        vm.refreshDeviceDiagnostics()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = ItachiTokens.colors.fastPath

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScreenHeader("VOICE Live", "SpeechRecognizer • TTS • Barge-in", onBack = onBack)

        // Language chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            AppLanguage.entries.forEach { entry ->
                FilterChip(
                    selected = entry == lang,
                    onClick = { vm.setLanguage(entry) },
                    label = { Text(entry.nativeLabel) },
                    modifier = Modifier.testTag("voice_lang_${entry.code}")
                )
            }
        }

        // Animated tactical waveform orb
        Box(
            modifier = Modifier
                .size(220.dp)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rBase = size.minDimension * 0.36f
                val pulse = if (voiceState.listening) voiceState.rmsLevel * 28f else if (voiceState.speaking) 16f else 4f
                drawCircle(
                    color = (if (voiceState.speaking) cyanColor else primaryColor).copy(alpha = 0.14f),
                    radius = rBase + pulse + 22f
                )
                drawCircle(
                    color = (if (voiceState.speaking) cyanColor else primaryColor).copy(alpha = 0.28f),
                    radius = rBase + pulse
                )
                // Vertical waveform bars inside orb
                val bars = 11
                val barW = 8f
                val gap = 10f
                val startX = center.x - ((bars * barW) + (bars - 1) * gap) / 2f
                for (i in 0 until bars) {
                    val factor = if (voiceState.listening) {
                        (0.25f + voiceState.rmsLevel * (0.4f + 0.6f * kotlin.math.abs(sin(i * 0.9f))))
                    } else if (voiceState.speaking) {
                        0.35f + 0.45f * kotlin.math.abs(sin(i * 0.7f))
                    } else {
                        0.16f
                    }
                    val bh = size.height * 0.36f * factor
                    drawRoundRect(
                        color = if (voiceState.speaking) cyanColor else primaryColor,
                        topLeft = Offset(startX + i * (barW + gap), center.y - bh / 2f),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }

        Text(
            text = when {
                voiceState.listening -> strings.listening
                voiceState.speaking -> "Speaking (${lang.nativeLabel})…"
                else -> strings.tapToSpeak
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    if (!hasMic) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else if (voiceState.listening) {
                        vm.voice.stopListening()
                    } else {
                        vm.voice.startListening(lang) { transcript ->
                            vm.sendChatPrompt(transcript, speakOutput = true)
                        }
                    }
                },
                shape = CircleShape,
                modifier = Modifier.height(56.dp).testTag("voice_toggle_mic_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (voiceState.listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(if (voiceState.listening) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (!hasMic) "Grant Mic" else if (voiceState.listening) strings.stop else "Speak")
            }

            OutlinedButton(
                onClick = { vm.voice.stopAll() },
                shape = CircleShape,
                modifier = Modifier.height(56.dp).testTag("voice_interrupt_button")
            ) {
                Icon(Icons.Rounded.VolumeOff, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Interrupt")
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (voiceState.partialText.isNotBlank() || voiceState.lastTranscript.isNotBlank()) {
                TacticalCard {
                    Text("Transcript", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
                    Spacer(Modifier.height(4.dp))
                    Text(voiceState.partialText.ifBlank { voiceState.lastTranscript }, style = MaterialTheme.typography.bodyLarge)
                }
            }

            when (val s = streamState) {
                is UiState.Streaming -> TacticalCard(borderColor = MaterialTheme.colorScheme.primary) {
                    Text("CORTEX Reply (Live)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(s.text, style = MaterialTheme.typography.bodyLarge)
                }
                is UiState.Success -> TacticalCard(borderColor = ItachiTokens.colors.verified) {
                    Text("Latest Reply", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                    Text(s.data, style = MaterialTheme.typography.bodyLarge)
                }
                is UiState.Error -> TacticalCard(borderColor = MaterialTheme.colorScheme.error) {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                else -> {}
            }

            if (voiceState.statusMessage.isNotBlank()) {
                TacticalCard(borderColor = ItachiTokens.colors.warning) {
                    Text(voiceState.statusMessage, style = MaterialTheme.typography.bodySmall, color = ItachiTokens.colors.warning)
                }
            }

            TacticalCard {
                Text("Voice Speed: ${String.format("%.1fx", prefs.voiceSpeed)}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = { vm.setVoiceSpeed(it) },
                    valueRange = 0.6f..1.8f,
                    steps = 5
                )
                Text(
                    "Offline fallback: device SpeechRecognizer & TTS packs used automatically when available. No background recording ever occurs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
