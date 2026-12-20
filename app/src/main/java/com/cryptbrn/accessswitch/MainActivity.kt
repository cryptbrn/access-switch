package com.cryptbrn.accessswitch

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class Notice(val id: Long, val ok: Boolean, val turnedOn: Boolean, val count: Int)

class A11yState(context: Context) {
    private val appContext = context.applicationContext
    private val controller = A11yController(appContext)
    private val handler = Handler(Looper.getMainLooper())
    private val refreshSoon = Runnable { refresh() }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = refreshLater()
    }
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshLater() }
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

    val allOn: Boolean get() = picked.isNotEmpty() && picked.all { it in enabled }
    val anyOn: Boolean get() = picked.any { it in enabled }

    private var noticeCounter = 0L

    fun start() {
        if (observing) return
        observing = true
        appContext.contentResolver.registerContentObserver(Settings.Secure.CONTENT_URI, true, observer)
        controller.prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        refresh()
    }

    fun stop() {
        if (!observing) return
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
        apps = controller.installedApps
        picked = controller.pickedApps()
        enabled = if (permission) controller.enabledApps() else emptySet()
    }

    fun toggleMaster() {
        val turnOn = !allOn
        val count = if (turnOn) picked - enabled else picked.intersect(enabled)
        notice = Notice(++noticeCounter, controller.setOn(turnOn), turnOn, count.size)
        refresh()
    }

    fun setPicked(app: AccessApp, isPicked: Boolean) {
        controller.setPicked(app.component, isPicked)
        refresh()
    }
}

class MainActivity : ComponentActivity() {
    private val state by lazy { A11yState(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AccessSwitchTheme {
                A11yApp(state)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        state.start()
    }

    override fun onStop() {
        state.stop()
        super.onStop()
    }
}

@Composable
private fun AccessSwitchTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun A11yApp(state: A11yState) {
    val snackbar = remember { SnackbarHostState() }
    val notice = state.notice
    val noticeText = notice?.let { noticeText(it) }

    LaunchedEffect(notice?.id) {
        if (noticeText != null) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(noticeText)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_full_name)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.permission) {
                PermissionCard(onCheckAgain = { state.refresh() })
            }
            MasterCard(state, enabled = state.permission)
            Text(
                stringResource(R.string.apps_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                stringResource(R.string.apps_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.apps.isEmpty()) {
                Text(stringResource(R.string.apps_empty))
            }
            for (app in state.apps) {
                AppRow(app, state, enabled = state.permission)
            }
        }
    }
}

@Composable
private fun PermissionCard(onCheckAgain: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val command = stringResource(R.string.permission_command)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(
                stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.permission_body), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SelectionContainer {
                    Text(
                        command,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("adb", command)))
                    }
                }) {
                    Text(stringResource(R.string.copy_command))
                }
                OutlinedButton(onClick = onCheckAgain) {
                    Text(stringResource(R.string.check_again))
                }
            }
            TextButton(
                onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) },
            ) {
                Text(stringResource(R.string.open_developer_options))
            }
        }
    }
}

@Composable
private fun MasterCard(state: A11yState, enabled: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.master_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Switch(
                    checked = state.allOn,
                    onCheckedChange = { state.toggleMaster() },
                    enabled = enabled && state.picked.isNotEmpty(),
                )
            }

            Spacer(Modifier.height(12.dp))
            val status = when {
                state.picked.isEmpty() -> stringResource(R.string.status_none)
                state.allOn -> stringResource(R.string.status_on)
                state.anyOn -> stringResource(R.string.status_mixed)
                else -> stringResource(R.string.status_off)
            }
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val count = pluralApps(state.picked.size)
            val hint = when {
                state.picked.isEmpty() -> stringResource(R.string.hint_none)
                state.allOn -> stringResource(R.string.hint_on, count)
                state.anyOn -> stringResource(R.string.hint_mixed)
                else -> stringResource(R.string.hint_off, count)
            }
            Text(hint, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AppRow(app: AccessApp, state: A11yState, enabled: Boolean) {
    val isPicked = app.component in state.picked
    val isOn = app.component in state.enabled
    val icon = remember(app.icon) { app.icon?.let { BitmapPainter(it.asImageBitmap()) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isPicked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { state.setPicked(app, it) },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                painter = icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(40.dp),
            )
        } else {
            Spacer(Modifier.size(40.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (isOn) R.string.app_on else R.string.app_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Checkbox(checked = isPicked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun noticeText(notice: Notice): String = when {
    !notice.ok -> stringResource(R.string.result_failed)
    notice.turnedOn -> stringResource(R.string.result_on, pluralApps(notice.count))
    else -> stringResource(R.string.result_off, pluralApps(notice.count))
}

@Composable
private fun pluralApps(count: Int): String =
    pluralStringResource(R.plurals.apps_count, count, count)
