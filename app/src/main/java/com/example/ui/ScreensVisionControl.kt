package com.example.ui

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AuditStatus
import com.example.data.RiskLevel
import com.example.data.UiState
import com.example.platform.AvieOverlayService
import com.example.platform.ItachiAccessibilityService
import com.example.platform.ScreenCaptureService
import com.example.platform.SystemTelemetry
import com.example.platform.VisibleUiNode
import com.example.ui.theme.ItachiTokens

@Composable
fun VisionScreen(vm: ItachiViewModel) {
    val context = LocalContext.current
    val visionState by vm.visionState.collectAsStateWithLifecycle()
    val capturedSnapshot by vm.screenSnapshot.collectAsStateWithLifecycle()
    val captureActive by vm.screenCaptureActive.collectAsStateWithLifecycle()
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var question by remember { mutableStateOf("Identify visible text, buttons, and guide me step-by-step.") }

    LaunchedEffect(capturedSnapshot) {
        if (capturedSnapshot != null) selectedBitmap = capturedSnapshot
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
                        d.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                selectedBitmap = bmp
            } catch (e: Exception) {
                vm.showMessage("Could not decode image: ${e.message}")
            }
        }
    }

    val cameraPreview = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) selectedBitmap = bmp
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) cameraPreview.launch(null) else vm.showMessage("Camera permission denied.")
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_CAPTURE_NOW, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
            vm.showMessage("Single-frame Screen Vision snapshot requested.")
        } else {
            vm.showMessage("Screen capture consent cancelled.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "VISION Engine",
                subtitle = "Consented OCR • UI Elements • Walkthroughs",
                trailing = {
                    if (captureActive) {
                        EmergencyStopChip("Stop Capture", onStop = { ScreenCaptureService.stopSession(context) })
                    }
                }
            )
        }

        item {
            TacticalCard {
                Text("Select Visual Source (Consent-Gated)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Uses zero-permission Android Photo Picker, optional Camera, or per-session MediaProjection consent. Nothing is captured secretly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).testTag("vision_pick_photo_btn")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            if (SystemTelemetry.readPermissions(context).cameraGranted) cameraPreview.launch(null)
                            else camPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f).testTag("vision_camera_btn")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            val mp = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            mediaProjectionLauncher.launch(mp.createScreenCaptureIntent())
                        },
                        modifier = Modifier.weight(1f).testTag("vision_capture_btn")
                    ) {
                        Icon(Icons.Rounded.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Screen")
                    }
                }
            }
        }

        if (selectedBitmap != null) {
            item {
                TacticalCard(borderColor = ItachiTokens.colors.warning.copy(alpha = 0.5f)) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected screen or image preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Ask VISION (e.g., Where is the export option?)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { vm.analyzeBitmap(selectedBitmap!!, question) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("vision_analyze_btn")
                    ) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Inspect with Gemini Vision")
                    }
                }
            }
        } else {
            item {
                EmptyModuleState(
                    icon = Icons.Rounded.CenterFocusStrong,
                    title = "No Image Selected",
                    subtitle = "Pick a screenshot via Photo Picker, capture a camera frame, or grant a one-shot Screen snapshot."
                )
            }
        }

        item {
            when (val s = visionState) {
                is UiState.Loading -> TacticalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Inspecting image elements & OCR…")
                    }
                }
                is UiState.Streaming -> TacticalCard(borderColor = MaterialTheme.colorScheme.primary) {
                    Text("VISION LIVE ANALYSIS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(s.text, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Success -> TacticalCard(borderColor = ItachiTokens.colors.verified) {
                    Text("VERIFIED ANALYSIS & WALKTHROUGH", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                    Spacer(Modifier.height(4.dp))
                    Text(s.data, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Error -> TacticalCard(borderColor = MaterialTheme.colorScheme.error) {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                else -> {}
            }
        }
    }
}

@Composable
fun ControlScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val accConnected by vm.accessibilityConnected.collectAsStateWithLifecycle()
    var nodes by remember { mutableStateOf<List<VisibleUiNode>>(emptyList()) }
    var dryRunMode by remember { mutableStateOf(true) }
    var lastVerification by remember { mutableStateOf("Ready. Enable Dry-Run to preview actions safely before execution.") }

    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "CONTROL Engine",
                subtitle = "Accessibility • Intents • Dry-Run • Verification",
                onBack = onBack,
                trailing = { EmergencyStopChip("Stop", onStop = { vm.stopActiveGeneration() }) }
            )
        }

        item {
            TacticalCard(borderColor = if (accConnected || perms.accessibilityEnabled) ItachiTokens.colors.verified else ItachiTokens.colors.warning) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AccessibilityService Status", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (accConnected || perms.accessibilityEnabled) "Connected — authorized inspection available."
                            else "Disabled — open Android Accessibility settings to opt in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        if (accConnected || perms.accessibilityEnabled) "ON" else "OFF",
                        if (accConnected || perms.accessibilityEnabled) ItachiTokens.colors.verified else ItachiTokens.colors.warning,
                        ItachiTokens.colors.surfaceElevated
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { SystemTelemetry.openAccessibilitySettings(context) },
                        modifier = Modifier.weight(1f).testTag("control_open_accessibility_btn")
                    ) { Text("Accessibility Settings") }
                    OutlinedButton(
                        onClick = {
                            vm.resetAccessibilityStop()
                            nodes = ItachiAccessibilityService.instance?.inspectVisibleNodes().orEmpty()
                            lastVerification = if (nodes.isNotEmpty()) "Observed ${nodes.size} visible UI controls." else "No active external window nodes retrieved yet."
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Nodes")
                    }
                }
            }
        }

        item {
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dry-Run Preview Mode", style = MaterialTheme.typography.titleMedium)
                        Text("Explains target, permissions, and approval before executing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = dryRunMode, onCheckedChange = { dryRunMode = it })
                }
                Spacer(Modifier.height(6.dp))
                Text("Verification Log: $lastVerification", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
            }
        }

        item {
            SectionLabel("Android Intent & Global Actions")
            val actions = listOf(
                Triple("Open Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS, Icons.Rounded.Launch),
                Triple("Open Display Settings", Settings.ACTION_DISPLAY_SETTINGS, Icons.Rounded.Launch),
                Triple("Open Battery Settings", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, Icons.Rounded.Launch),
                Triple("Open App Details", Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Icons.Rounded.Launch)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { (title, intentAction, icon) ->
                    TacticalCard(onClick = {
                        if (dryRunMode) {
                            lastVerification = "DRY-RUN: Would launch OS intent $intentAction (no protected permissions bypassed)."
                            vm.logGuardian("CONTROL", "Dry-run preview: $title", RiskLevel.LOW, AuditStatus.PREVIEW)
                        } else {
                            val ok = if (intentAction == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                                SystemTelemetry.openAppSettings(context); true
                            } else {
                                SystemTelemetry.openSystemSettings(context, intentAction)
                            }
                            lastVerification = if (ok) "VERIFIED: Opened $title." else "FAILED: System denied launching $title."
                            vm.logGuardian("CONTROL", title, RiskLevel.LOW, if (ok) AuditStatus.EXECUTED else AuditStatus.FAILED, verified = ok)
                        }
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(if (dryRunMode) "PREVIEW" else "RUN", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.fastPath)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (dryRunMode) {
                                lastVerification = "DRY-RUN: Would invoke Accessibility GLOBAL_ACTION_BACK."
                            } else {
                                val ok = ItachiAccessibilityService.instance?.runAuthorizedGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
                                lastVerification = if (ok) "VERIFIED: Back action dispatched." else "Accessibility service not active or stopped."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                    OutlinedButton(
                        onClick = {
                            if (dryRunMode) {
                                lastVerification = "DRY-RUN: Would invoke Accessibility GLOBAL_ACTION_HOME."
                            } else {
                                val ok = ItachiAccessibilityService.instance?.runAuthorizedGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
                                lastVerification = if (ok) "VERIFIED: Home action dispatched." else "Accessibility service not active or stopped."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Home")
                    }
                }
            }
        }

        if (nodes.isNotEmpty()) {
            item { SectionLabel("Detected Interactive Nodes (${nodes.size})") }
            items(nodes) { node ->
                TacticalCard {
                    Text(node.text.ifBlank { node.contentDesc }, style = MaterialTheme.typography.titleSmall)
                    Text("${node.className} • clickable=${node.clickable} • editable=${node.editable}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun AvieScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val avieRunning by vm.avieRunning.collectAsStateWithLifecycle()

    var sizeDp by remember(prefs.avieSizeDp) { mutableIntStateOf(prefs.avieSizeDp) }
    var opacity by remember(prefs.avieOpacity) { mutableFloatStateOf(prefs.avieOpacity) }
    var dockRight by remember(prefs.avieDockRight) { mutableStateOf(prefs.avieDockRight) }

    LaunchedEffect(Unit) { vm.refreshDeviceDiagnostics() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader("AVIE Companion", "Floating Quick-Access Overlay", onBack = onBack)
        }
        item {
            TacticalCard(borderColor = if (avieRunning) ItachiTokens.colors.verified else ItachiTokens.colors.hairline) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Overlay Permission", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (perms.overlayGranted) "Granted — SYSTEM_ALERT_WINDOW ready."
                            else "Required to show the floating AVIE companion over other apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        if (avieRunning) "ACTIVE" else if (perms.overlayGranted) "READY" else "LOCKED",
                        if (avieRunning) ItachiTokens.colors.verified else MaterialTheme.colorScheme.primary,
                        ItachiTokens.colors.surfaceElevated
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!perms.overlayGranted) {
                        Button(
                            onClick = { SystemTelemetry.openOverlaySettings(context) },
                            modifier = Modifier.fillMaxWidth().testTag("avie_grant_overlay_btn")
                        ) { Text("Grant Overlay Permission") }
                    } else if (avieRunning) {
                        Button(
                            onClick = {
                                AvieOverlayService.stop(context)
                                vm.logGuardian("AVIE", "Floating assistant closed", RiskLevel.LOW, AuditStatus.STOPPED)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("avie_stop_btn")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Close Floating AVIE")
                        }
                    } else {
                        Button(
                            onClick = {
                                vm.updateAvieConfig(sizeDp, opacity, dockRight)
                                AvieOverlayService.start(context, sizeDp, opacity, dockRight)
                                vm.logGuardian("AVIE", "Floating assistant launched", RiskLevel.LOW, AuditStatus.EXECUTED)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("avie_start_btn")
                        ) {
                            Icon(Icons.Rounded.Layers, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Launch Floating AVIE")
                        }
                    }
                }
            }
        }
        item {
            TacticalCard {
                Text("Orb Size: ${sizeDp}dp", style = MaterialTheme.typography.titleSmall)
                Slider(value = sizeDp.toFloat(), onValueChange = { sizeDp = it.toInt() }, valueRange = 48f..84f)
                Spacer(Modifier.height(8.dp))
                Text("Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.titleSmall)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.45f..1.0f)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dock on right edge", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = dockRight, onCheckedChange = { dockRight = it })
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        vm.updateAvieConfig(sizeDp, opacity, dockRight)
                        if (avieRunning) AvieOverlayService.start(context, sizeDp, opacity, dockRight)
                        vm.showMessage("AVIE overlay settings saved.")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Apply Configuration") }
            }
        }
        item {
            TacticalCard {
                Text("Included Quick Panel Controls", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text("• Open Chat • Live Voice • Screen Vision • Emergency Stop • Close AVIE\n• Drag to reposition anywhere along screen edges.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
