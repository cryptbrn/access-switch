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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class Notice(val id: Long, val outcome: Outcome, val alwaysShow: Boolean)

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
    var masterOn by mutableStateOf(false)
        private set
    var values by mutableStateOf<Map<SettingKey, String?>>(emptyMap())
        private set
    var saved by mutableStateOf<Map<SettingKey, String>>(emptyMap())
        private set
    var included by mutableStateOf<Set<String>>(emptySet())
        private set
    var includedApps by mutableStateOf<Set<String>>(emptySet())
        private set
    var enabledApps by mutableStateOf<Set<String>>(emptySet())
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set

    val installedApps: List<AppService> get() = controller.installedApps
    val appsOn: Boolean get() = enabledApps.any { it in includedApps }

    private var noticeCounter = 0L

    fun start() {
        if (observing) return
        observing = true
        val resolver = appContext.contentResolver
        for (uri in listOf(Settings.Secure.CONTENT_URI, Settings.System.CONTENT_URI, Settings.Global.CONTENT_URI)) {
            resolver.registerContentObserver(uri, true, observer)
        }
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
        masterOn = controller.masterOn
        values = if (permission) controller.readAll() else emptyMap()
        saved = controller.saved()
        included = controller.includedFeatures()
        includedApps = controller.includedApps()
        enabledApps = if (permission) controller.enabledApps() else emptySet()
    }

    fun toggleMaster() {
        val outcome = if (masterOn) controller.turnOff() else controller.turnOn()
        notice = Notice(++noticeCounter, outcome, alwaysShow = true)
        refresh()
    }

    fun toggleFeature(feature: Feature) {
        val outcome = controller.setFeature(feature, enabled = !feature.isOn(values))
        notice = Notice(++noticeCounter, outcome, alwaysShow = false)
        refresh()
    }

    fun setIncluded(feature: Feature, included: Boolean) {
        controller.setFeatureIncluded(feature.id, included)
        refresh()
    }

    fun toggleApps() {
        val outcome = controller.setApps(!appsOn)
        notice = Notice(++noticeCounter, outcome, alwaysShow = false)
        refresh()
    }

    fun clearPickedApps() {
        controller.clearIncludedApps()
        refresh()
    }

    fun setAppIncluded(component: String, included: Boolean) {
        controller.setAppIncluded(component, included)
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
    val noticeText = notice?.let { outcomeText(it.outcome, it.alwaysShow) }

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
                stringResource(R.string.features_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                stringResource(R.string.list_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppsRow(state, enabled = state.permission)
            for (feature in FEATURES) {
                FeatureRow(feature, state, enabled = state.permission)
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
    val anyOn = FEATURES.any { it.isOn(state.values) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.master_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(if (state.masterOn) R.string.master_on else R.string.master_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Switch(checked = state.masterOn, onCheckedChange = { state.toggleMaster() }, enabled = enabled)
            }

            Spacer(Modifier.height(12.dp))
            val scope = when {
                state.includedApps.isEmpty() -> pluralSettings(state.saved.size)
                state.saved.isEmpty() -> stringResource(R.string.scope_apps)
                else -> stringResource(R.string.scope_both, pluralSettings(state.saved.size))
            }
            val line = when {
                state.saved.isEmpty() && state.includedApps.isEmpty() -> stringResource(R.string.saved_none)
                state.masterOn -> stringResource(R.string.master_on_hint, scope)
                else -> stringResource(R.string.master_off_hint, scope)
            }
            Text(line, style = MaterialTheme.typography.bodyMedium)

            if (!state.masterOn && anyOn) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.features_on_while_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun AppsRow(state: A11yState, enabled: Boolean) {
    var choosing by remember { mutableStateOf(false) }
    val picked = state.includedApps.isNotEmpty()

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(
                    value = picked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = { checked ->
                        if (checked) choosing = true else state.clearPickedApps()
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = picked, onCheckedChange = null, enabled = enabled)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(stringResource(R.string.feat_apps), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.feat_apps_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (picked) {
                    Text(
                        stringResource(
                            R.string.apps_picked,
                            pluralStringResource(R.plurals.apps_count, state.includedApps.size, state.includedApps.size),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        TextButton(enabled = enabled, onClick = { choosing = true }) {
            Text(stringResource(R.string.choose_apps))
        }
        Switch(
            checked = state.appsOn,
            enabled = enabled && picked,
            onCheckedChange = { state.toggleApps() },
        )
    }

    if (choosing) {
        AppsDialog(state, onDismiss = { choosing = false })
    }
}

@Composable
private fun AppsDialog(state: A11yState, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_apps_title)) },
        text = {
            if (state.installedApps.isEmpty()) {
                Text(stringResource(R.string.choose_apps_none))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (app in state.installedApps) {
                        val checked = app.component in state.includedApps
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = { state.setAppIncluded(app.component, it) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(app.label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
    )
}

@Composable
private fun FeatureRow(feature: Feature, state: A11yState, enabled: Boolean) {
    val context = LocalContext.current
    val included = feature.id in state.included
    val on = feature.isOn(state.values)
    val remembered = feature.isRemembered(state.saved)
    val needsSetup = !on && !remembered && !feature.canSwitchOnByItself

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(
                    value = included,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = { state.setIncluded(feature, it) },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = included, onCheckedChange = null, enabled = enabled)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(stringResource(feature.title), style = MaterialTheme.typography.bodyLarge)
                if (feature.hint != 0) {
                    Text(
                        stringResource(feature.hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (remembered) {
                    Text(
                        stringResource(R.string.saved_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (needsSetup) {
            TextButton(
                enabled = enabled,
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            ) {
                Text(stringResource(R.string.set_up))
            }
        }
        Switch(
            checked = on,
            enabled = enabled && !needsSetup,
            onCheckedChange = { state.toggleFeature(feature) },
        )
    }
}

@Composable
private fun outcomeText(outcome: Outcome, alwaysShow: Boolean): String? = when (outcome) {
    is Outcome.Changed -> buildString {
        if (outcome.remembered > 0) {
            append(stringResource(R.string.result_off, pluralSettings(outcome.remembered)))
        }
        if (outcome.restored > 0 && alwaysShow) {
            append(stringResource(R.string.result_on, pluralSettings(outcome.restored)))
        }
        if (outcome.failed.isNotEmpty()) {
            if (isNotEmpty()) append(' ')
            append(stringResource(R.string.result_failures, pluralSettings(outcome.failed.size)))
        }
    }.takeIf { it.isNotEmpty() }

    Outcome.NothingOn -> stringResource(R.string.result_nothing_on)
    Outcome.NothingSaved -> stringResource(R.string.result_nothing_to_restore)
    Outcome.NeedsSetup -> stringResource(R.string.needs_system_setup)
}

@Composable
private fun pluralSettings(count: Int): String =
    pluralStringResource(R.plurals.settings_count, count, count)
