package com.cryptbrn.accessswitch

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityManager

data class AppService(val component: String, val label: String)

sealed class Outcome {
    data class Changed(val remembered: Int, val restored: Int, val failed: List<SettingKey>) : Outcome()

        data object NothingOn : Outcome()

    data object NothingSaved : Outcome()

    data object NeedsSetup : Outcome()
}

class A11yController(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    init {
        val stale = prefs.all.keys.filter { name ->
            name.startsWith("saved.") && ALL_KEYS.none { prefKey(it) == name }
        }
        if (stale.isNotEmpty()) {
            val editor = prefs.edit()
            for (name in stale) editor.remove(name)
            editor.apply()
        }
    }

    fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val masterOn: Boolean get() = prefs.getBoolean(KEY_MASTER_ON, false)

        fun includedFeatures(): Set<String> =
        prefs.getStringSet(KEY_INCLUDED_FEATURES, null)?.toSet() ?: FEATURES.map { it.id }.toSet()

    fun setFeatureIncluded(id: String, included: Boolean) {
        val set = includedFeatures().toMutableSet()
        if (included) set += id else set -= id
        prefs.edit().putStringSet(KEY_INCLUDED_FEATURES, set).apply()
    }

        fun includedApps(): Set<String> = prefs.getStringSet(KEY_INCLUDED_APPS, null)?.toSet() ?: emptySet()

    fun setAppIncluded(component: String, included: Boolean) {
        val set = includedApps().toMutableSet()
        if (included) set += component else set -= component
        prefs.edit().putStringSet(KEY_INCLUDED_APPS, set).apply()
    }

    fun clearIncludedApps() {
        prefs.edit().putStringSet(KEY_INCLUDED_APPS, emptySet()).apply()
    }

    val installedApps: List<AppService> by lazy {
        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val pm = appContext.packageManager
        val services = manager?.installedAccessibilityServiceList.orEmpty().mapNotNull { info ->
            val resolve = info.resolveInfo ?: return@mapNotNull null
            val service = resolve.serviceInfo ?: return@mapNotNull null
            val component = ComponentName(service.packageName, service.name).flattenToString()
            @Suppress("UNNECESSARY_SAFE_CALL")
            val label = resolve.loadLabel(pm)?.toString() ?: service.packageName
            AppService(component, label)
        }
        // One app can have several services: tell them apart.
        services.groupBy { it.label }.flatMap { (label, group) ->
            if (group.size == 1) group else group.map { it.copy(label = "$label (${it.component.substringAfterLast('.')})") }
        }.sortedBy { it.label.lowercase() }
    }

    fun enabledApps(): Set<String> =
        APPS_KEY.read(resolver)?.split(':')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    private fun writeApps(apps: Set<String>) = APPS_KEY.write(resolver, apps.joinToString(":"))

        fun saved(): Map<SettingKey, String> {
        val out = LinkedHashMap<SettingKey, String>()
        for (key in ALL_KEYS) prefs.getString(prefKey(key), null)?.let { out[key] = it }
        return out
    }

        fun readAll(): Map<SettingKey, String?> =
        ALL_KEYS.associateWith { key -> runCatching { key.read(resolver) }.getOrNull() }

    private fun includedKeys(): Set<SettingKey> =
        FEATURES.filter { it.id in includedFeatures() }.flatMap { it.keys }.toSet()

    fun turnOff(): Outcome {
        val included = includedKeys()
        val on = readAll().filter { (key, value) -> key in included && !key.isOff(value) }
        val apps = enabledApps().intersect(includedApps())
        prefs.edit().putBoolean(KEY_MASTER_ON, false).apply()
        if (on.isEmpty() && apps.isEmpty()) return Outcome.NothingOn

        val editor = prefs.edit()
        for (key in ALL_KEYS) editor.remove(prefKey(key))
        for ((key, value) in on) editor.putString(prefKey(key), value)
        editor.apply()

        val failed = mutableListOf<SettingKey>()
        for (key in on.keys) runCatching { key.write(resolver, key.offValue) }.onFailure { failed += key }
        if (apps.isNotEmpty()) {
            runCatching { writeApps(enabledApps() - apps) }.onFailure { failed += APPS_KEY }
        }
        return Outcome.Changed(remembered = on.size + apps.size - failed.size, restored = 0, failed = failed)
    }

    fun turnOn(): Outcome {
        val included = includedKeys()
        val saved = saved().filterKeys { it in included }
        val apps = includedApps() - enabledApps()
        prefs.edit().putBoolean(KEY_MASTER_ON, true).apply()
        if (saved.isEmpty() && apps.isEmpty()) return Outcome.NothingSaved

        val failed = mutableListOf<SettingKey>()
        for ((key, value) in saved) runCatching { key.write(resolver, value) }.onFailure { failed += key }
        if (apps.isNotEmpty()) {
            runCatching { writeApps(enabledApps() + apps) }.onFailure { failed += APPS_KEY }
        }
        return Outcome.Changed(remembered = 0, restored = saved.size + apps.size - failed.size, failed = failed)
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

        fun setApps(enabled: Boolean): Outcome {
        val included = includedApps()
        if (included.isEmpty()) return Outcome.NeedsSetup
        val current = enabledApps()
        val target = if (enabled) current + included else current - included
        if (target == current) return Outcome.Changed(remembered = 0, restored = 0, failed = emptyList())
        val result = runCatching { writeApps(target) }
        return Outcome.Changed(
            remembered = 0,
            restored = if (result.isSuccess) 1 else 0,
            failed = if (result.isSuccess) emptyList() else listOf(APPS_KEY),
        )
    }

    private fun prefKey(key: SettingKey) = "saved.${key.id}"

    private companion object {
        const val PREFS = "access_switch"
        const val KEY_MASTER_ON = "master_on"
        const val KEY_INCLUDED_FEATURES = "included_features"
        const val KEY_INCLUDED_APPS = "included_apps"
    }
}
