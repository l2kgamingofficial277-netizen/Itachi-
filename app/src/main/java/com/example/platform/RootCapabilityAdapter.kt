package com.example.platform

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

data class RootCapabilityReport(
    val rootDetected: Boolean,
    val environmentName: String,
    val binaryFoundAt: String,
    val authorizationState: String,
    val capabilities: List<CapabilityItem>
)

data class CapabilityItem(
    val name: String,
    val available: Boolean,
    val mode: String,
    val reason: String
)

/**
 * Read-only, non-invasive Root Capability Adapter supporting Magisk, KernelSU, APatch, and Non-Root fallback.
 * Never attempts to bypass Android security protections or execute unapproved root commands.
 */
object RootCapabilityAdapter {
    private val knownSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/data/adb/magisk/magisk",
        "/data/adb/ksu/bin/ksud",
        "/data/adb/ap/bin/apd"
    )

    fun inspect(context: Context, sysStatus: SystemPermissionsStatus): RootCapabilityReport {
        val pm = context.packageManager
        val hasMagisk = isInstalled(pm, "com.topjohnwu.magisk")
        val hasKernelSu = isInstalled(pm, "me.weishu.kernelsu")
        val hasApatch = isInstalled(pm, "me.bmax.apatch")
        val foundPath = knownSuPaths.firstOrNull { path ->
            try { File(path).exists() } catch (_: Exception) { false }
        }.orEmpty()

        val envName = when {
            hasMagisk -> "Magisk"
            hasKernelSu -> "KernelSU"
            hasApatch -> "APatch"
            foundPath.isNotEmpty() -> "Generic su environment"
            else -> "Non-Root Standard Android"
        }
        val detected = hasMagisk || hasKernelSu || hasApatch || foundPath.isNotEmpty()
        val authState = if (detected) {
            "Detected (read-only check; grant only per-action via root manager)"
        } else {
            "Not detected — running full Non-Root mode"
        }

        val items = listOf(
            CapabilityItem("CORTEX AI + Streaming Chat", true, "Non-Root", "Available via Firebase AI Logic."),
            CapabilityItem("Cloud Sync + Local Room Memory", true, "Non-Root", "Firestore + encrypted local cache."),
            CapabilityItem("Voice (SpeechRecognizer + TTS)", sysStatus.micGranted, "Non-Root", if (sysStatus.micGranted) "Microphone ready." else "Grant RECORD_AUDIO permission."),
            CapabilityItem("Screen Vision (Photo Picker / Camera)", true, "Non-Root", "Zero-permission Photo Picker always ready."),
            CapabilityItem("Live Screen Capture (MediaProjection)", true, "Non-Root", "Requires per-session OS consent dialog."),
            CapabilityItem("AVIE Floating Overlay", sysStatus.overlayGranted, "Non-Root", if (sysStatus.overlayGranted) "SYSTEM_ALERT_WINDOW granted." else "Enable 'Display over other apps'."),
            CapabilityItem("UI Control (AccessibilityService)", sysStatus.accessibilityEnabled, "Non-Root", if (sysStatus.accessibilityEnabled) "Itachi Control enabled." else "Enable in Accessibility settings."),
            CapabilityItem("Notification Access", sysStatus.notificationListenerEnabled, "Non-Root", if (sysStatus.notificationListenerEnabled) "Active." else "Optional: grant in Notification Access settings."),
            CapabilityItem("Elevated Shell / System Controls", detected, "Root Optional", if (detected) "$envName detected. Per-action approval enforced." else "Unavailable without Magisk / KernelSU / APatch."),
            CapabilityItem("Protected Banking/DRM Screen Read", false, "Restricted", "Intentionally blocked by Android FLAG_SECURE for user safety.")
        )

        return RootCapabilityReport(
            rootDetected = detected,
            environmentName = envName,
            binaryFoundAt = foundPath.ifEmpty { "None" },
            authorizationState = authState,
            capabilities = items
        )
    }

    private fun isInstalled(pm: PackageManager, pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }
}
