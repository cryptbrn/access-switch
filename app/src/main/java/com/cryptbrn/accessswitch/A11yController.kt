package com.cryptbrn.accessswitch

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager

sealed class Outcome {
        data class Changed(val remembered: Int, val restored: Int, val failed: List<SettingKey>) : Outcome()

        data object NothingOn : Outcome()

        data object NothingSaved : Outcome()

        data object NeedsSetup : Outcome()
}

class A11yController(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

        val masterOn: Boolean get() = prefs.getBoolean(KEY_MASTER_ON, false)

        fun saved(): Map<SettingKey, String> {
        val out = LinkedHashMap<SettingKey, String>()
        for (key in ALL_KEYS) prefs.getString(prefKey(key), null)?.let { out[key] = it }
        return out
    }

        fun readAll(): Map<SettingKey, String?> =
        ALL_KEYS.associateWith { key -> runCatching { key.read(resolver) }.getOrNull() }

        fun turnOff(): Outcome {
        val current = readAll()
        val on = current.filter { (key, value) -> !key.isOff(value) }
        prefs.edit().putBoolean(KEY_MASTER_ON, false).apply()
        if (on.isEmpty()) return Outcome.NothingOn

        val editor = prefs.edit()
        for (key in ALL_KEYS) editor.remove(prefKey(key))
        for ((key, value) in on) editor.putString(prefKey(key), value)
        editor.apply()

        val failed = mutableListOf<SettingKey>()
        for (key in on.keys) runCatching { key.write(resolver, key.offValue) }.onFailure { failed += key }
        return Outcome.Changed(remembered = on.size - failed.size, restored = 0, failed = failed)
    }

        fun turnOn(): Outcome {
        val saved = saved()
        prefs.edit().putBoolean(KEY_MASTER_ON, true).apply()
        if (saved.isEmpty()) return Outcome.NothingSaved

        val failed = mutableListOf<SettingKey>()
        for ((key, value) in saved) runCatching { key.write(resolver, value) }.onFailure { failed += key }
        return Outcome.Changed(remembered = 0, restored = saved.size - failed.size, failed = failed)
    }

        fun setFeature(feature: Feature, enabled: Boolean): Outcome {
        val current = readAll()
        val saved = saved()
        val failed = mutableListOf<SettingKey>()
        var changed = 0
        for (key in feature.keys) {
            val target = if (enabled) saved[key] ?: key.onValue else key.offValue
            if (target == null) continue
            if (enabled && !key.isOff(current[key])) continue
            if (!enabled && key.isOff(current[key])) continue
            runCatching { key.write(resolver, target) }
                .onSuccess { changed++ }
                .onFailure { failed += key }
        }
        if (changed == 0 && failed.isEmpty() && enabled) return Outcome.NeedsSetup
        return Outcome.Changed(remembered = 0, restored = changed, failed = failed)
    }

    private fun prefKey(key: SettingKey) = "saved.${key.id}"

    private companion object {
        const val PREFS = "access_switch"
        const val KEY_MASTER_ON = "master_on"
    }
}
