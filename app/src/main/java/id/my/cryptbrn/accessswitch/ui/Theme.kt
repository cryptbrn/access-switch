package id.my.cryptbrn.accessswitch.ui

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun AccessSwitchTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = remember(dark) { pickScheme(context, dark) }
    MaterialTheme(colorScheme = scheme, content = content)
}

private fun pickScheme(context: Context, dark: Boolean): ColorScheme {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) {
            return dynamicDarkColorScheme(context)
        }
        return dynamicLightColorScheme(context)
    }
    if (dark) {
        return darkColorScheme()
    }
    return lightColorScheme()
}
