package com.raidalarm.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class RaidListenerService : NotificationListenerService() {

    private var lastTrigger = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        val prefs = Prefs.get(this)

        val pkgFilter = prefs.getString(Prefs.PACKAGE, "")?.trim().orEmpty()
        if (pkgFilter.isNotEmpty() && sbn.packageName != pkgFilter) return

        val extras = sbn.notification.extras
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
        ).joinToString(" ") { it?.toString().orEmpty() }

        val keywords = prefs.getString(Prefs.KEYWORDS, Prefs.DEFAULT_KEYWORDS)
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (keywords.none { text.contains(it, ignoreCase = true) }) return

        val now = System.currentTimeMillis()
        if (now - lastTrigger < 15_000) return
        lastTrigger = now

        AlarmPlayer.start(this)
    }
}
