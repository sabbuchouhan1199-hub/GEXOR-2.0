package com.gexor.runtime.data.preferences

import androidx.core.content.edit
import android.content.Context

enum class Appearance(val label: String) {
    SYSTEM("System default"), LIGHT("Light"), DARK("Dark")
}

class AppearancePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun read() = Appearance.entries.firstOrNull {
        it.name == preferences.getString("mode", null)
    } ?: Appearance.SYSTEM

    fun write(mode: Appearance) = preferences.edit { putString("mode", mode.name) }
}
