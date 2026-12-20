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

internal fun targetServices(enabled: Set<String>, picked: Set<String>, on: Boolean): Set<String> {
    if (on) {
        return enabled + picked
    }
    return enabled - picked
}

internal fun parseServices(raw: String?): Set<String> {
    if (raw == null) {
        return emptySet()
    }
    return raw.split(':').filter { it.isNotBlank() }.toSet()
}

internal fun isAllOn(picked: Set<String>, enabled: Set<String>): Boolean {
    if (picked.isEmpty()) {
        return false
    }
    return picked.all { it in enabled }
}

internal fun isAnyOn(picked: Set<String>, enabled: Set<String>): Boolean {
    return picked.any { it in enabled }
}

class A11yController(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val icons = mutableMapOf<String, Bitmap>()
    val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasPermission(): Boolean {
        val state = appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
        return state == PackageManager.PERMISSION_GRANTED
    }

    fun installedApps(): List<AccessApp> {
        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val pm = appContext.packageManager
        val found = manager?.installedAccessibilityServiceList.orEmpty()
        val apps = ArrayList<AccessApp>()
        for (info in found) {
            val resolve = info.resolveInfo
            if (resolve == null) {
                continue
            }
            val service = resolve.serviceInfo
            if (service == null) {
                continue
            }
            val component = ComponentName(service.packageName, service.name).flattenToString()
            var label = service.packageName
            @Suppress("UNNECESSARY_SAFE_CALL")
            val loaded = resolve.loadLabel(pm)?.toString()
            if (loaded != null) {
                label = loaded
            }
            var icon = icons[component]
            if (icon == null) {
                icon = loadIcon(resolve, pm)
                if (icon != null) {
                    icons[component] = icon
                }
            }
            apps.add(AccessApp(component, label, icon))
        }

        // One app can have several services: tell them apart.
        val result = ArrayList<AccessApp>()
        for ((label, group) in apps.groupBy { it.label }) {
            if (group.size == 1) {
                result.add(group[0])
            } else {
                for (app in group) {
                    val suffix = app.component.substringAfterLast('.')
                    result.add(app.copy(label = "$label ($suffix)"))
                }
            }
        }
        return result.sortedBy { it.label.lowercase() }
    }

    private fun loadIcon(resolve: ResolveInfo, pm: PackageManager): Bitmap? {
        val size = appContext.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        try {
            val drawable = resolve.loadIcon(pm)
            return drawable.toBitmap(size, size)
        } catch (e: Exception) {
            return null
        }
    }

    fun pickedApps(): Set<String> {
        val stored = prefs.getStringSet(KEY_PICKED, null)
        if (stored == null) {
            return emptySet()
        }
        return stored.toSet()
    }

    fun setPicked(component: String, picked: Boolean) {
        val set = pickedApps().toMutableSet()
        if (picked) {
            set.add(component)
        } else {
            set.remove(component)
        }
        prefs.edit().putStringSet(KEY_PICKED, set).apply()
    }

    fun enabledApps(): Set<String> {
        val raw = Settings.Secure.getString(resolver, ENABLED_SERVICES)
        return parseServices(raw)
    }

    fun isOn(): Boolean {
        return isAllOn(pickedApps(), enabledApps())
    }

    /** @return false when the phone refused the change. */
    fun setOn(on: Boolean): Boolean {
        val picked = pickedApps()
        if (picked.isEmpty()) {
            return true
        }
        val target = targetServices(enabledApps(), picked, on)
        try {
            return Settings.Secure.putString(resolver, ENABLED_SERVICES, target.joinToString(":"))
        } catch (e: Exception) {
            return false
        }
    }

    companion object {
        const val ENABLED_SERVICES = "enabled_accessibility_services"
        private const val PREFS = "access_switch"
        private const val KEY_PICKED = "picked_apps"
    }
}
