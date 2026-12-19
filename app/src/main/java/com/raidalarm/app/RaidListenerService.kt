package com.raidalarm.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class RaidListenerService : NotificationListenerService() {

    private var lastTrigger = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        Prefs.get(this).edit().putLong("connected_at", System.currentTimeMillis()).apply()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Prefs.get(this).edit().putLong("connected_at", 0L).apply()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        val prefs = Prefs.get(this)
        val extras = sbn.notification.extras
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
        ).joinToString(" ") { it?.toString().orEmpty() }

        fun note(result: String) {
            prefs.edit()
                .putString("last_seen", "${sbn.packageName}\n${text.take(100)}\n$result")
                .apply()
        }

        val pkgFilter = prefs.getString(Prefs.PACKAGE, "")?.trim().orEmpty()
        if (pkgFilter.isNotEmpty() && sbn.packageName != pkgFilter) {
            note("تم تجاهله: اسم الحزمة لا يطابق")
            return
        }

        val keywords = prefs.getString(Prefs.KEYWORDS, Prefs.DEFAULT_KEYWORDS)
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (keywords.none { text.contains(it, ignoreCase = true) }) {
            note("تم تجاهله: لا يحتوي كلمة مفتاحية")
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastTrigger < 15_000) {
            note("تم تجاهله: إنذار سابق قبل أقل من 15 ثانية")
            return
        }
        lastTrigger = now

        note("تم تشغيل الإنذار")
        AlarmPlayer.start(this)
    }
}
