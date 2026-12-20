package id.my.cryptbrn.accessswitch.ui

import android.content.ClipData
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import id.my.cryptbrn.accessswitch.R
import id.my.cryptbrn.accessswitch.core.AccessApp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun A11yApp(state: A11yState) {
    var showingAbout by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showingAbout) { showingAbout = false }

    if (showingAbout) {
        AboutScreen(permissionGranted = state.permission, onBack = { showingAbout = false })
        return
    }

    val snackbar = remember { SnackbarHostState() }
    val notice = state.notice
    var message: String? = null
    if (notice != null) {
        message = noticeText(notice)
    }

    LaunchedEffect(notice?.id) {
        if (message != null) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_full_name)) },
                actions = {
                    IconButton(onClick = { showingAbout = true }) {
                        Icon(
                            painterResource(R.drawable.ic_info),
                            contentDescription = stringResource(R.string.about_title),
                        )
                    }
                },
            )
        },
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
            var status = stringResource(R.string.status_off)
            if (state.picked.isEmpty()) {
                status = stringResource(R.string.status_none)
            } else if (state.allOn) {
                status = stringResource(R.string.status_on)
            } else if (state.anyOn) {
                status = stringResource(R.string.status_mixed)
            }
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val count = pluralApps(state.picked.size)
            var hint = stringResource(R.string.hint_off, count)
            if (state.picked.isEmpty()) {
                hint = stringResource(R.string.hint_none)
            } else if (state.allOn) {
                hint = stringResource(R.string.hint_on, count)
            } else if (state.anyOn) {
                hint = stringResource(R.string.hint_mixed)
            }
            Text(hint, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AppRow(app: AccessApp, state: A11yState, enabled: Boolean) {
    val isPicked = app.component in state.picked
    val isOn = app.component in state.enabled
    val icon = remember(app.icon) { iconPainterOf(app) }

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
            var stateText = R.string.app_off
            if (isOn) {
                stateText = R.string.app_on
            }
            Text(
                stringResource(stateText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Checkbox(checked = isPicked, onCheckedChange = null, enabled = enabled)
    }
}

private fun iconPainterOf(app: AccessApp): BitmapPainter? {
    val bitmap = app.icon
    if (bitmap == null) {
        return null
    }
    return BitmapPainter(bitmap.asImageBitmap())
}

@Composable
private fun noticeText(notice: Notice): String {
    if (!notice.ok) {
        return stringResource(R.string.result_failed)
    }
    if (notice.turnedOn) {
        return stringResource(R.string.result_on, pluralApps(notice.count))
    }
    return stringResource(R.string.result_off, pluralApps(notice.count))
}

@Composable
private fun pluralApps(count: Int): String {
    return pluralStringResource(R.plurals.apps_count, count, count)
}
