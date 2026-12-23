package com.raidalarm.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper

object AlarmPlayer {
    private const val CHANNEL_ID = "raid_alarm"
    private const val NOTIF_ID = 1001

    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { stop(appContext) }
    private var appContext: Context? = null

    fun start(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        stop(ctx)

        val prefs = Prefs.get(ctx)

        // رفع صوت المنبّه إلى المستوى الذي اختاره المستخدم
        val pct = prefs.getInt("alarm_volume", 100).coerceIn(10, 100)
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val level = Math.round(max * pct / 100f).coerceIn(1, max)
        am.setStreamVolume(AudioManager.STREAM_ALARM, level, 0)

        val custom = prefs.getString(Prefs.SOUND, null)?.let { Uri.parse(it) }
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        player = tryPlay(ctx, custom) ?: tryPlay(ctx, fallback)

        val seconds = prefs.getInt(Prefs.DURATION, Prefs.DEFAULT_DURATION).coerceIn(3, 300)
        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, seconds * 1000L)

        showStopNotification(ctx)
    }

    private fun tryPlay(ctx: Context, uri: Uri?): MediaPlayer? {
        if (uri == null) return null
        return try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(ctx, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            null
        }
    }

    fun stop(context: Context?) {
        handler.removeCallbacks(autoStop)
        player?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) {}
            it.release()
        }
        player = null
        context?.let {
            (it.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(NOTIF_ID)
        }
    }

    private fun showStopNotification(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "إنذار الغارة", NotificationManager.IMPORTANCE_HIGH)
        )
        val stopIntent = PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, StopReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("قاعدتك تتعرض للهجوم!")
            .setContentText("اضغط لإيقاف الإنذار")
            .setContentIntent(stopIntent)
            .addAction(Notification.Action.Builder(null, "إيقاف", stopIntent).build())
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, notification)
    }
}
