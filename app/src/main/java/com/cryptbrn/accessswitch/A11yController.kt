package com.cryptbrn.accessswitch

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.graphics.drawable.toBitmap

data class AccessApp(val component: String, val label: String, val icon: Bitmap?)

class A11yController(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    init {
        val stale = prefs.all.keys.filter { it != KEY_PICKED }
        if (stale.isNotEmpty()) {
            val editor = prefs.edit()
            for (name in stale) editor.remove(name)
            editor.apply()
        }
    }

    fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val installedApps: List<AccessApp> by lazy {
        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val pm = appContext.packageManager
        val iconSize = appContext.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        val apps = manager?.installedAccessibilityServiceList.orEmpty().mapNotNull { info ->
            val resolve = info.resolveInfo ?: return@mapNotNull null
            val service = resolve.serviceInfo ?: return@mapNotNull null
            val component = ComponentName(service.packageName, service.name).flattenToString()
            @Suppress("UNNECESSARY_SAFE_CALL")
            val label = resolve.loadLabel(pm)?.toString() ?: service.packageName
            val icon = runCatching { resolve.loadIcon(pm)?.toBitmap(iconSize, iconSize) }.getOrNull()
            AccessApp(component, label, icon)
        }
        // One app can have several services: tell them apart.
        apps.groupBy { it.label }.flatMap { (label, group) ->
            if (group.size == 1) group else group.map { it.copy(label = "$label (${it.component.substringAfterLast('.')})") }
        }.sortedBy { it.label.lowercase() }
    }

    fun pickedApps(): Set<String> = prefs.getStringSet(KEY_PICKED, null)?.toSet() ?: emptySet()

    fun setPicked(component: String, picked: Boolean) {
        val set = pickedApps().toMutableSet()
        if (picked) set += component else set -= component
        prefs.edit().putStringSet(KEY_PICKED, set).apply()
    }

    fun enabledApps(): Set<String> =
        Settings.Secure.getString(resolver, ENABLED_SERVICES)
            ?.split(':')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    fun isOn(): Boolean {
        val picked = pickedApps()
        return picked.isNotEmpty() && picked.all { it in enabledApps() }
    }

    fun anyOn(): Boolean = pickedApps().any { it in enabledApps() }

    /** @return false when the phone refused the change. */
    fun setOn(on: Boolean): Boolean {
        val picked = pickedApps()
        if (picked.isEmpty()) return false
        val enabled = enabledApps()
        val target = if (on) enabled + picked else enabled - picked
        return Settings.Secure.putString(resolver, ENABLED_SERVICES, target.joinToString(":"))
    }

    private companion object {
        const val PREFS = "access_switch"
        const val KEY_PICKED = "picked_apps"
        const val ENABLED_SERVICES = "enabled_accessibility_services"
    }
}
