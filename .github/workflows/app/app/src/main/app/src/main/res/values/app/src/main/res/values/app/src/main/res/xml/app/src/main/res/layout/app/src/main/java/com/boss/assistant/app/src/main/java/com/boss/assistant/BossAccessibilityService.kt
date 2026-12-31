package com.boss.assistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class BossAccessibilityService : AccessibilityService() {
    companion object {
        var instance: BossAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // WhatsApp send button auto-tap helper
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val root = rootInActiveWindow ?: return
            findAndClickSend(root)
        }
    }

    private fun findAndClickSend(node: android.view.accessibility.AccessibilityNodeInfo?) {
        if (node == null) return
        val text = node.text?.toString() ?: node.contentDescription?.toString()
        if (text == "Send" || text == "SEND" || text == "بھیجیں") {
            node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
            return
        }
        for (i in 0 until node.childCount) {
            findAndClickSend(node.getChild(i))
        }
    }

    override fun onInterrupt() {}
}
