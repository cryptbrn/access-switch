package com.cryptbrn.accessswitch

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class Notice(val id: Long, val outcome: Outcome, val alwaysShow: Boolean)

class A11yState(context: Context) {
    private val controller = A11yController(context)

    var permission by mutableStateOf(false)
        private set
    var masterOn by mutableStateOf(false)
        private set
    var values by mutableStateOf<Map<SettingKey, String?>>(emptyMap())
        private set
    var saved by mutableStateOf<Map<SettingKey, String>>(emptyMap())
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set

    private var noticeCounter = 0L

    fun refresh() {
        permission = controller.hasPermission()
        masterOn = controller.masterOn
        values = if (permission) controller.readAll() else emptyMap()
        saved = controller.saved()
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
}

class MainActivity : ComponentActivity() {
    private val state by lazy { A11yState(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                A11yApp(state)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        state.refresh()
    }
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
            val remembered = pluralSettings(state.saved.size)
            val line = when {
                state.saved.isEmpty() -> stringResource(R.string.saved_none)
                state.masterOn -> stringResource(R.string.master_on_hint, remembered)
                else -> stringResource(R.string.master_off_hint, remembered)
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
private fun FeatureRow(feature: Feature, state: A11yState, enabled: Boolean) {
    val context = LocalContext.current
    val on = feature.isOn(state.values)
    val remembered = feature.isRemembered(state.saved)
    val needsSetup = !on && !remembered && !feature.canSwitchOnByItself

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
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
        Spacer(Modifier.width(8.dp))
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
