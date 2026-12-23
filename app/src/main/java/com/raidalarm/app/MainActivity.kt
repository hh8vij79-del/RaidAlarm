package com.raidalarm.app

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val pickSoundCode = 42
    private lateinit var status: TextView
    private lateinit var diag: TextView
    private lateinit var keywords: EditText
    private lateinit var pkg: EditText
    private lateinit var duration: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs.get(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        fun label(t: String) = TextView(this).apply {
            text = t
            textSize = 15f
            setPadding(0, 32, 0, 8)
            gravity = Gravity.START
        }

        fun button(t: String, onClick: () -> Unit) = Button(this).apply {
            text = t
            setOnClickListener { onClick() }
        }

        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.bg_header)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (180 * resources.displayMetrics.density).toInt()
            )
        })

        root.addView(TextView(this).apply {
            text = "إنذار الغارة"
            textSize = 26f
            setPadding(0, 24, 0, 0)
        })

        status = TextView(this).apply { textSize = 16f; setPadding(0, 24, 0, 8) }
        root.addView(status)

        diag = TextView(this).apply { textSize = 13f; setPadding(0, 8, 0, 16) }
        root.addView(diag)

        root.addView(button("1) منح الوصول إلى الإشعارات") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(button("2) استثناء التطبيق من توفير البطارية") { requestBatteryExemption() })

        root.addView(label("كلمات تشغّل الإنذار (افصل بينها بفاصلة)"))
        keywords = EditText(this).apply {
            setText(prefs.getString(Prefs.KEYWORDS, Prefs.DEFAULT_KEYWORDS))
        }
        root.addView(keywords)

        root.addView(label("اسم حزمة اللعبة (اختياري، اتركه فارغًا لأي تطبيق)"))
        pkg = EditText(this).apply {
            setText(prefs.getString(Prefs.PACKAGE, ""))
            hint = "com.example.game"
        }
        root.addView(pkg)

        root.addView(label("مدة الإنذار بالثواني"))
        duration = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt(Prefs.DURATION, Prefs.DEFAULT_DURATION).toString())
        }
        root.addView(duration)

        val savedVolume = prefs.getInt("alarm_volume", 100).coerceIn(10, 100)
        val volumeLabel = label("مستوى صوت الإنذار: $savedVolume%")
        root.addView(volumeLabel)
        root.addView(SeekBar(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            max = 100
            min = 10
            progress = savedVolume
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    volumeLabel.text = "مستوى صوت الإنذار: $p%"
                    Prefs.get(this@MainActivity).edit().putInt("alarm_volume", p).apply()
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        root.addView(button("حفظ الإعدادات") { save() })
        root.addView(button("اختيار ملف صوت الإنذار") { pickSound() })
        root.addView(button("اختبار الإنذار") { save(); AlarmPlayer.start(this) })
        root.addView(button("إيقاف الإنذار") { AlarmPlayer.stop(this) })

        setContentView(ScrollView(this).apply {
            setBackgroundResource(R.drawable.bg_app)
            addView(root)
        })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        status.text = if (enabled) "✅ الوصول إلى الإشعارات مفعّل" else "❌ الوصول إلى الإشعارات غير مفعّل"

        if (enabled) {
            try {
                NotificationListenerService.requestRebind(
                    ComponentName(this, RaidListenerService::class.java)
                )
            } catch (_: Exception) {}
        }

        val prefs = Prefs.get(this)
        val connected = prefs.getLong("connected_at", 0L) > 0
        val conn = if (connected) "🟢 الخدمة متصلة" else "🔴 الخدمة غير متصلة"
        val last = prefs.getString("last_seen", null) ?: "لم يلتقط التطبيق أي إشعار بعد"
        val alarm = prefs.getString("last_alarm", null) ?: "لم يعمل الإنذار بعد"
        diag.text = "$conn\n\nآخر إنذار عمل:\n$alarm\n\nآخر إشعار التقطه:\n$last"
    }

    private fun save() {
        val seconds = duration.text.toString().toIntOrNull() ?: Prefs.DEFAULT_DURATION
        Prefs.get(this).edit()
            .putString(Prefs.KEYWORDS, keywords.text.toString())
            .putString(Prefs.PACKAGE, pkg.text.toString().trim())
            .putInt(Prefs.DURATION, seconds)
            .apply()
        Toast.makeText(this, "تم الحفظ", Toast.LENGTH_SHORT).show()
    }

    private fun pickSound() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        startActivityForResult(intent, pickSoundCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickSoundCode && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            Prefs.get(this).edit().putString(Prefs.SOUND, uri.toString()).apply()
            Toast.makeText(this, "تم اختيار الملف", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "التطبيق مستثنى بالفعل", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName"))
        )
    }
}
