package com.boss.assistant

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BossNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == "com.whatsapp" || sbn.packageName.contains("sms") || sbn.packageName.contains("messaging")) {
            val extras = sbn.notification.extras
            val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
            val text = extras.getString(Notification.EXTRA_TEXT) ?: ""
            if (text.isNotBlank() && BossService.instance != null) {
                BossService.instance?.speak("Boss, $title se message aaya: $text")
            }
        }
    }
}
