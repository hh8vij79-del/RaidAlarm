package com.raidalarm.app

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val KEYWORDS = "keywords"
    const val PACKAGE = "package"
    const val DURATION = "duration"
    const val SOUND = "sound"

    const val DEFAULT_KEYWORDS = "تتعرض للهجوم,being raided,under attack"
    const val DEFAULT_DURATION = 20

    fun get(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("raid_alarm", Context.MODE_PRIVATE)
}
