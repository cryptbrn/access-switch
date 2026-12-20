package id.my.cryptbrn.accessswitch.ui

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import id.my.cryptbrn.accessswitch.core.A11yController
import id.my.cryptbrn.accessswitch.core.AccessApp
import id.my.cryptbrn.accessswitch.core.isAllOn
import id.my.cryptbrn.accessswitch.core.isAnyOn

class Notice(val id: Long, val ok: Boolean, val turnedOn: Boolean, val count: Int)

class A11yState(context: Context) {
    private val appContext = context.applicationContext
    private val controller = A11yController(appContext)
    private val handler = Handler(Looper.getMainLooper())
    private val refreshSoon = Runnable { refresh() }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            refreshLater()
        }
    }
    private val prefsListener = object : SharedPreferences.OnSharedPreferenceChangeListener {
        override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
            refreshLater()
        }
    }
    private var observing = false

    var permission by mutableStateOf(false)
        private set
    var apps by mutableStateOf<List<AccessApp>>(emptyList())
        private set
    var picked by mutableStateOf<Set<String>>(emptySet())
        private set
    var enabled by mutableStateOf<Set<String>>(emptySet())
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set

    val allOn: Boolean
        get() {
            return isAllOn(picked, enabled)
        }

    val anyOn: Boolean
        get() {
            return isAnyOn(picked, enabled)
        }

    private var noticeCounter = 0L

    fun start() {
        if (observing) {
            return
        }
        observing = true
        val setting = Settings.Secure.getUriFor(A11yController.ENABLED_SERVICES)
        appContext.contentResolver.registerContentObserver(setting, false, observer)
        controller.prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        refresh()
    }

    fun stop() {
        if (!observing) {
            return
        }
        observing = false
        appContext.contentResolver.unregisterContentObserver(observer)
        controller.prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        handler.removeCallbacks(refreshSoon)
    }

    private fun refreshLater() {
        handler.removeCallbacks(refreshSoon)
        handler.postDelayed(refreshSoon, 150)
    }

    fun refresh() {
        permission = controller.hasPermission()
        apps = controller.installedApps()
        picked = controller.pickedApps()
        var currentlyEnabled = emptySet<String>()
        if (permission) {
            currentlyEnabled = controller.enabledApps()
        }
        enabled = currentlyEnabled
    }

    fun toggleMaster() {
        val turnOn = !allOn
        var count = emptySet<String>()
        if (turnOn) {
            count = picked - enabled
        } else {
            count = picked.intersect(enabled)
        }
        val ok = controller.setOn(turnOn)
        noticeCounter = noticeCounter + 1
        notice = Notice(noticeCounter, ok, turnOn, count.size)
        refresh()
    }

    fun setPicked(app: AccessApp, isPicked: Boolean) {
        controller.setPicked(app.component, isPicked)
        refresh()
    }
}
