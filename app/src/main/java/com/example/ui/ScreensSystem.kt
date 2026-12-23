package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.data.AuditStatus
import com.example.data.ProviderConfig
import com.example.data.ProviderKind
import com.example.data.UiState
import com.example.platform.SystemTelemetry
import com.example.ui.theme.ItachiTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SystemHubScreen(vm: ItachiViewModel, onNavigate: (String) -> Unit) {
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val root by vm.rootReport.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    val items = listOf(
        Triple("NEXUS AI Providers", "Gemini AI Logic + Custom Endpoints (Keystore)", Routes.NEXUS),
        Triple("GUARDIAN Security", "Permissions, Approvals & Emergency Stop", Routes.GUARDIAN),
        Triple("Root & Non-Root Caps", "${root.environmentName} • Capability Matrix", Routes.ROOT_CAPS),
        Triple("Usage & Resources", "Battery, RAM, Storage & $0.00 Cap", Routes.USAGE),
        Triple("CLOUD Sync & Account", "Google Sign-In & Firestore Status", Routes.CLOUD),
        Triple("Activity History", "Immutable Guardian Audit Log", Routes.HISTORY),
        Triple("Permission Setup", "Mic ${if (perms.micGranted) "✓" else "✗"} • Overlay ${if (perms.overlayGranted) "✓" else "✗"} • Acc ${if (perms.accessibilityEnabled) "✓" else "✗"}", Routes.PERMISSIONS),
        Triple("Settings", "Theme (Dark/Light), Language (BN/EN/HI), Voice", Routes.SETTINGS),
        Triple("About & Diagnostics", "OpenSky/Roamies Map, Licenses & 30-Point Plan", Routes.ABOUT)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("SYSTEM Control", "Security • Providers • Diagnostics") }
        items(items, key = { it.third }) { (title, sub, route) ->
            TacticalCard(onClick = { onNavigate(route) }, modifier = Modifier.testTag("sys_nav_$route")) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PermissionsSetupScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshDeviceDiagnostics() }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshDeviceDiagnostics() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshDeviceDiagnostics() }

    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                "Permission Setup",
                "Transparent, least-privilege opt-in",
                onBack = onBack,
                trailing = { IconButton(onClick = { vm.refreshDeviceDiagnostics() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") } }
            )
        }
        item {
            PermissionRow("Microphone (VOICE)", "Live SpeechRecognizer input.", perms.micGranted) {
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        item {
            PermissionRow("Camera (VISION)", "Optional camera frame analysis.", perms.cameraGranted) {
                camLauncher.launch(Manifest.permission.CAMERA)
            }
        }
        item {
            PermissionRow("Notifications", "Reminders & overnight draft reports.", perms.notificationsGranted) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else SystemTelemetry.openAppSettings(context)
            }
        }
        item {
            PermissionRow("Display Over Apps (AVIE)", "SYSTEM_ALERT_WINDOW floating bubble.", perms.overlayGranted) {
                SystemTelemetry.openOverlaySettings(context)
            }
        }
        item {
            PermissionRow("Accessibility (CONTROL)", "Disclosed screen node guide & approved steps.", perms.accessibilityEnabled) {
                SystemTelemetry.openAccessibilitySettings(context)
            }
        }
        item {
            PermissionRow("Notification Access", "Optional awareness of incoming alerts.", perms.notificationListenerEnabled) {
                SystemTelemetry.openNotificationListenerSettings(context)
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, desc: String, granted: Boolean, onAction: () -> Unit) {
    TacticalCard(borderColor = if (granted) ItachiTokens.colors.verified.copy(alpha = 0.45f) else ItachiTokens.colors.hairline) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                StatusPill("GRANTED", ItachiTokens.colors.verified, ItachiTokens.colors.verifiedContainer)
            } else {
                Button(onClick = onAction) { Text("Enable") }
            }
        }
    }
}

@Composable
fun NexusProvidersScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val state by vm.providersState.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    val customProviders = (state as? UiState.Success)?.data.orEmpty()
    val builtInGemini = remember {
        ProviderConfig(
            id = "default_gemini",
            name = "Gemini (Firebase AI Logic)",
            kind = ProviderKind.GEMINI_AI_LOGIC.name,
            baseUrl = "",
            modelName = "gemini-4-hydrogen -> gemini-3.5-flash-lite",
            enabled = true,
            priority = 1L,
            lastStatus = "App Check Protected • No API Key Needed",
            requiresPaidWarning = false
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                "NEXUS Provider Hub",
                "Gemini Default • BYO OpenAI/OpenRouter/Ollama",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { showAdd = true }, modifier = Modifier.testTag("nexus_add_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Provider")
                    }
                }
            )
        }
        item {
            TacticalCard(
                borderColor = if (prefs.activeProviderId == builtInGemini.id) MaterialTheme.colorScheme.primary else ItachiTokens.colors.hairline
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(builtInGemini.name, style = MaterialTheme.typography.titleMedium)
                        Text(builtInGemini.modelName, style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
                        Text(builtInGemini.lastStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(if (prefs.activeProviderId == "default_gemini") "ACTIVE" else "READY", ItachiTokens.colors.verified, ItachiTokens.colors.verifiedContainer)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.activateProvider("default_gemini") }, modifier = Modifier.weight(1f)) { Text("Use Default") }
                    OutlinedButton(onClick = { vm.testProvider(builtInGemini) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test")
                    }
                }
            }
        }
        if (customProviders.isNotEmpty()) {
            item { SectionLabel("Custom Endpoints (Secrets Encrypted in Android Keystore)") }
            items(customProviders, key = { it.id.ifBlank { it.name } }) { prov ->
                val isActive = prefs.activeProviderId == prov.id
                TacticalCard(borderColor = if (isActive) MaterialTheme.colorScheme.primary else ItachiTokens.colors.hairline) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prov.name, style = MaterialTheme.typography.titleMedium)
                            Text("${prov.kind} • ${prov.modelName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${prov.lastStatus} • ${prov.lastLatencyMs}ms • Key stored: ${if (vm.vault.hasSecret(prov.id)) "YES" else "NO"}", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
                        }
                        IconButton(onClick = { vm.deleteProvider(prov.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Provider") }
                    }
                    if (prov.requiresPaidWarning) {
                        Text("Paid warning: only activates when you explicitly select it.", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.warning)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.activateProvider(prov.id) }, modifier = Modifier.weight(1f)) { Text(if (isActive) "Active" else "Activate") }
                        OutlinedButton(onClick = { vm.testProvider(prov) }, modifier = Modifier.weight(1f)) { Text("Test") }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(ProviderKind.OPENAI_COMPAT) }
        var url by remember { mutableStateOf(kind.defaultUrl) }
        var model by remember { mutableStateOf(kind.defaultModel) }
        var apiKey by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Custom AI / MCP Endpoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ProviderKind.OPENAI_COMPAT, ProviderKind.OPENROUTER, ProviderKind.LOCAL_OLLAMA, ProviderKind.MCP_SERVER).forEach { k ->
                            FilterChip(selected = kind == k, onClick = {
                                kind = k; url = k.defaultUrl; model = k.defaultModel
                            }, label = { Text(k.name.substringBefore("_")) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Base URL") }, singleLine = true)
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model Name") }, singleLine = true)
                    OutlinedTextField(
                        value = apiKey, onValueChange = { apiKey = it },
                        label = { Text("API Key (Keystore-encrypted, local only)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveProvider(name.ifBlank { kind.label }, kind, url, model, apiKey)
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CloudSettingsScreen(vm: ItachiViewModel, onBack: () -> Unit, onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val user = Firebase.auth.currentUser

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("CLOUD & Account", "Google Sign-In • Firestore Sync", onBack = onBack) }
        item {
            TacticalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = ItachiTokens.colors.verified)
                    Column {
                        Text(user?.displayName ?: "Authenticated User", style = MaterialTheme.typography.titleMedium)
                        Text(user?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Network: ${telemetry.networkLabel} • Remote data strictly isolated under your Google UID.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cloud Sync Active", style = MaterialTheme.typography.titleMedium)
                        Text("Mirrors memories, tasks, workflows, and logs to Firestore + local Room cache.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = prefs.cloudSyncEnabled, onCheckedChange = { vm.setCloudSync(it) })
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { signOutUser(credentialManager, scope, onSignedOut) },
                modifier = Modifier.fillMaxWidth().testTag("cloud_sign_out_btn")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out & Clear Credential Session")
            }
        }
    }
}

@Composable
fun RootCapabilitiesScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val report by vm.rootReport.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                "Root & Non-Root Caps",
                "Magisk • KernelSU • APatch • Universal",
                onBack = onBack,
                trailing = { IconButton(onClick = { vm.refreshDeviceDiagnostics() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") } }
            )
        }
        item {
            TacticalCard(borderColor = if (report.rootDetected) ItachiTokens.colors.warning else ItachiTokens.colors.verified) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = if (report.rootDetected) ItachiTokens.colors.warning else ItachiTokens.colors.verified)
                    Column {
                        Text(report.environmentName, style = MaterialTheme.typography.titleMedium)
                        Text("Root detected: ${if (report.rootDetected) "YES" else "NO"} • Binary: ${report.binaryFoundAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(report.authorizationState, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(report.capabilities, key = { it.name }) { cap ->
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cap.name, style = MaterialTheme.typography.titleSmall)
                        Text("${cap.mode} • ${cap.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        if (cap.available) "OK" else "N/A",
                        if (cap.available) ItachiTokens.colors.verified else ItachiTokens.colors.warning,
                        ItachiTokens.colors.surfaceElevated,
                        dot = false
                    )
                }
            }
        }
    }
}

@Composable
fun GuardianScreen(vm: ItachiViewModel, onBack: () -> Unit, onOpenPermissions: () -> Unit) {
    val auditState by vm.auditState.collectAsStateWithLifecycle()
    val pending = (auditState as? UiState.Success)?.data.orEmpty().filter { it.status == AuditStatus.PENDING_APPROVAL.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("GUARDIAN Security", "Approval Gates • Zero-Trust Controls", onBack = onBack) }
        item {
            TacticalCard(borderColor = MaterialTheme.colorScheme.error) {
                Text("Emergency Stop & Session Safety", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Text("Immediately stops active AI streams, speech playback/listening, Screen Capture, Accessibility actions, and scheduled jobs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmergencyStopChip("EMERGENCY STOP", onStop = { vm.stopActiveGeneration() }, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { vm.cancelAllBackgroundJobs() }, modifier = Modifier.weight(1f)) { Text("Stop Jobs") }
                }
            }
        }
        item {
            OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Manage Runtime & Special Permissions")
            }
        }
        item { SectionLabel("Pending Approvals (${pending.size})") }
        if (pending.isEmpty()) {
            item {
                TacticalCard {
                    Text("No pending consequential actions. Payments, publishing, external messaging, and privileged changes always require explicit approval.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(pending, key = { it.id }) { entry ->
                TacticalCard(borderColor = ItachiTokens.colors.warning) {
                    Text("${entry.module} • ${entry.action}", style = MaterialTheme.typography.titleSmall)
                    Text(entry.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.resolveApproval(entry, true) }, modifier = Modifier.weight(1f)) { Text("Approve") }
                        OutlinedButton(onClick = { vm.resolveApproval(entry, false) }, modifier = Modifier.weight(1f)) { Text("Deny") }
                    }
                }
            }
        }
    }
}

@Composable
fun UsageResourceScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("Usage & Resources", "Budget Cap • Battery • RAM • Storage", onBack = onBack) }
        item {
            TacticalCard(borderColor = ItachiTokens.colors.verified.copy(alpha = 0.5f)) {
                Text("Extra Spending Budget: $${String.format("%.2f", prefs.extraSpendBudgetUsd)}", style = MaterialTheme.typography.titleMedium, color = ItachiTokens.colors.verified)
                Spacer(Modifier.height(4.dp))
                Text("Default cap is $0.00. Never switches silently to paid APIs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("Daily AI Requests: ${prefs.apiRequestsToday} / ${prefs.dailyRequestLimit}", style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { (prefs.apiRequestsToday.toFloat() / prefs.dailyRequestLimit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text("Last model latency: ${prefs.lastLatencyMs}ms", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
            }
        }
        item {
            TacticalCard {
                Text("Device Telemetry", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Battery: ${telemetry.batteryPercent}% (${if (telemetry.charging) "Charging" else "Discharging"})", style = MaterialTheme.typography.bodyMedium)
                Text("RAM Used: ${telemetry.ramUsedMb} MB / ${telemetry.ramTotalMb} MB", style = MaterialTheme.typography.bodyMedium)
                Text("Storage Free: ${String.format("%.1f", telemetry.storageFreeGb)} GB / ${String.format("%.1f", telemetry.storageTotalGb)} GB", style = MaterialTheme.typography.bodyMedium)
                Text("Network: ${telemetry.networkLabel} (${if (telemetry.networkOnline) "Online" else "Offline"})", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun ActivityHistoryScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val auditState by vm.auditState.collectAsStateWithLifecycle()
    val entries = (auditState as? UiState.Success)?.data.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { ScreenHeader("Activity History", "Guardian Audit Log (${entries.size})", onBack = onBack) }
        if (entries.isEmpty()) {
            item { EmptyModuleState(Icons.Rounded.Shield, "No Events Logged", "Actions, approvals, and stops appear here automatically.") }
        } else {
            items(entries, key = { it.id.ifBlank { "${it.module}_${it.action}" } }) { e ->
                TacticalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(e.module, ItachiTokens.colors.fastPath, ItachiTokens.colors.fastPathContainer, dot = false)
                        StatusPill(
                            e.status,
                            if (e.status == "FAILED" || e.status == "STOPPED") MaterialTheme.colorScheme.error else ItachiTokens.colors.verified,
                            ItachiTokens.colors.surfaceElevated,
                            dot = false
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(e.action, style = MaterialTheme.typography.titleSmall)
                    if (e.reason.isNotBlank()) {
                        Text(e.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val lang = AppLanguage.fromCode(prefs.languageCode)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("Settings", "Theme • Language • Limits", onBack = onBack) }
        item {
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Dark Obsidian Theme", style = MaterialTheme.typography.titleMedium)
                        Text("Switch off for crisp Alabaster Light Mode.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = prefs.darkTheme, onCheckedChange = { vm.setDarkTheme(it) }, modifier = Modifier.testTag("settings_theme_switch"))
                }
            }
        }
        item {
            TacticalCard {
                Text("Default Language", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { entry ->
                        FilterChip(selected = entry == lang, onClick = { vm.setLanguage(entry) }, label = { Text(entry.nativeLabel) })
                    }
                }
            }
        }
        item {
            TacticalCard {
                Text("Daily Request Cap: ${prefs.dailyRequestLimit}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.dailyRequestLimit.toFloat(),
                    onValueChange = { vm.setDailyRequestLimit(it.toInt()) },
                    valueRange = 20f..1000f
                )
                Spacer(Modifier.height(8.dp))
                Text("Voice Speed: ${String.format("%.1fx", prefs.voiceSpeed)}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.voiceSpeed,
                    onValueChange = { vm.setVoiceSpeed(it) },
                    valueRange = 0.6f..1.8f
                )
            }
        }
    }
}

@Composable
fun AboutDiagnosticsScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val checklist by vm.testChecklist.collectAsStateWithLifecycle()
    val passedCount = checklist.count { it.passed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("About & Diagnostics", "v4.0 • Licenses • 30-Point Test Plan", onBack = onBack) }
        item {
            TacticalCard {
                Text("Project Itachi Mobile v4.0", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text("Native Android Kotlin + Jetpack Compose edition implementing all 12 core modules.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text("Reference Attribution & License Compliance", style = MaterialTheme.typography.titleSmall)
                Text(
                    "• OpenSky (MIT): voice/screen assistant, element labeling, fast shortcuts, multi-provider & stop patterns.\n• Roamies (AGPL-3.0): persistent companion memory, routines, walkthrough cards & skills concepts.\nAll Android code, UI, and artwork are authored natively from scratch with no copied desktop source code or third-party character assets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            SectionLabel("30-Point Acceptance Checklist ($passedCount/30 Verified)")
        }
        items(checklist, key = { it.number }) { item ->
            TacticalCard(onClick = { vm.toggleTestChecklistItem(item.number) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = item.passed, onCheckedChange = { vm.toggleTestChecklistItem(item.number) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.number}. ${item.title}", style = MaterialTheme.typography.titleSmall)
                        Text(item.expectation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
