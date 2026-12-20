package id.my.cryptbrn.accessswitch.core

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.graphics.drawable.toBitmap

internal fun targetServices(enabled: Set<String>, picked: Set<String>, on: Boolean): Set<String> =
    if (on) enabled + picked else enabled - picked

internal fun parseServices(raw: String?): Set<String> =
    raw?.split(':')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

internal fun isAllOn(picked: Set<String>, enabled: Set<String>): Boolean =
    picked.isNotEmpty() && picked.all { it in enabled }

internal fun isAnyOn(picked: Set<String>, enabled: Set<String>): Boolean = picked.any { it in enabled }

class A11yController(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val icons = mutableMapOf<String, Bitmap>()
    val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun installedApps(): List<AccessApp> {
        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val pm = appContext.packageManager
        val apps = manager?.installedAccessibilityServiceList.orEmpty().mapNotNull { info ->
            val resolve = info.resolveInfo ?: return@mapNotNull null
            val service = resolve.serviceInfo ?: return@mapNotNull null
            val component = ComponentName(service.packageName, service.name).flattenToString()
            @Suppress("UNNECESSARY_SAFE_CALL")
            val label = resolve.loadLabel(pm)?.toString() ?: service.packageName
            AccessApp(component, label, icons[component] ?: loadIcon(resolve, pm)?.also { icons[component] = it })
        }
        // One app can have several services: tell them apart.
        return apps.groupBy { it.label }.flatMap { (label, group) ->
            if (group.size == 1) group else group.map { it.copy(label = "$label (${it.component.substringAfterLast('.')})") }
        }.sortedBy { it.label.lowercase() }
    }

    private fun loadIcon(resolve: ResolveInfo, pm: PackageManager): Bitmap? {
        val size = appContext.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        return runCatching { resolve.loadIcon(pm)?.toBitmap(size, size) }.getOrNull()
    }

    fun pickedApps(): Set<String> = prefs.getStringSet(KEY_PICKED, null)?.toSet() ?: emptySet()

    fun setPicked(component: String, picked: Boolean) {
        val set = pickedApps().toMutableSet()
        if (picked) set += component else set -= component
        prefs.edit().putStringSet(KEY_PICKED, set).apply()
    }

    fun enabledApps(): Set<String> =
        parseServices(Settings.Secure.getString(resolver, ENABLED_SERVICES))

    fun isOn(): Boolean = isAllOn(pickedApps(), enabledApps())

            /** @return false when the phone refused the change. */
    fun setOn(on: Boolean): Boolean {
        val picked = pickedApps()
        if (picked.isEmpty()) return true
        val target = targetServices(enabledApps(), picked, on)
        return runCatching {
            Settings.Secure.putString(resolver, ENABLED_SERVICES, target.joinToString(":"))
        }.getOrDefault(false)
    }

    companion object {
        const val ENABLED_SERVICES = "enabled_accessibility_services"
        private const val PREFS = "access_switch"
        private const val KEY_PICKED = "picked_apps"
    }
}
