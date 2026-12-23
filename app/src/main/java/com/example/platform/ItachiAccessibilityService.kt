package com.example.platform

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VisibleUiNode(
    val text: String,
    val contentDesc: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean
)

/**
 * Disclosed, user-activated AccessibilityService for Project Itachi Mobile's CONTROL module.
 * Never performs silent actions: all actions are explicitly triggered/approved by the user.
 */
class ItachiAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (emergencyStopped) return
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            _lastPackage.value = pkg
        }
    }

    override fun onInterrupt() {
        _connected.value = false
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        _connected.value = false
    }

    fun inspectVisibleNodes(maxCount: Int = 24): List<VisibleUiNode> {
        val root = rootInActiveWindow ?: return emptyList()
        val found = mutableListOf<VisibleUiNode>()
        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || found.size >= maxCount) return
            val label = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if ((label.isNotEmpty() || desc.isNotEmpty()) && (node.isClickable || node.isEditable || label.length <= 60)) {
                found.add(
                    VisibleUiNode(
                        text = label.take(60),
                        contentDesc = desc.take(60),
                        className = node.className?.toString()?.substringAfterLast('.').orEmpty(),
                        clickable = node.isClickable,
                        editable = node.isEditable
                    )
                )
            }
            for (i in 0 until node.childCount) {
                if (found.size >= maxCount) break
                traverse(node.getChild(i))
            }
        }
        traverse(root)
        return found
    }

    fun runAuthorizedGlobalAction(action: Int): Boolean {
        if (emergencyStopped) return false
        return performGlobalAction(action)
    }

    companion object {
        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        private val _lastPackage = MutableStateFlow("")
        val lastPackage: StateFlow<String> = _lastPackage.asStateFlow()

        @Volatile
        var emergencyStopped: Boolean = false

        @Volatile
        var instance: ItachiAccessibilityService? = null

        fun stopAllActions() {
            emergencyStopped = true
        }

        fun resetStopFlag() {
            emergencyStopped = false
        }
    }
}
