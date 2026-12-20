package com.cryptbrn.accessswitch

import android.content.ContentResolver
import android.provider.Settings
import androidx.annotation.StringRes

enum class Table { SECURE, SYSTEM, GLOBAL }

class SettingKey(
    val table: Table,
    val name: String,
        val offValue: String,
        val onValue: String? = "1",
) {
    val id: String get() = "${table.name}:$name"

    fun read(resolver: ContentResolver): String? = when (table) {
        Table.SECURE -> Settings.Secure.getString(resolver, name)
        Table.SYSTEM -> Settings.System.getString(resolver, name)
        Table.GLOBAL -> Settings.Global.getString(resolver, name)
    }

        fun write(resolver: ContentResolver, value: String) {
        val ok = when (table) {
            Table.SECURE -> Settings.Secure.putString(resolver, name, value)
            Table.SYSTEM -> Settings.System.putString(resolver, name, value)
            Table.GLOBAL -> Settings.Global.putString(resolver, name, value)
        }
        check(ok) { "Setting $name was rejected" }
    }

        fun isOff(value: String?): Boolean {
        if (value == null || value == offValue) return true
        val v = value.toFloatOrNull()
        val off = offValue.toFloatOrNull()
        return v != null && off != null && v == off
    }
}

data class Feature(
    val id: String,
    @param:StringRes val title: Int,
        @param:StringRes val hint: Int,
    val keys: List<SettingKey>,
) {
    fun isOn(values: Map<SettingKey, String?>): Boolean = keys.any { !it.isOff(values[it]) }

    fun isRemembered(saved: Map<SettingKey, String>): Boolean = keys.any { saved.containsKey(it) }

        val canSwitchOnByItself: Boolean get() = keys.all { it.onValue != null }
}

private fun secure(name: String, off: String = "0", on: String? = "1") =
    SettingKey(Table.SECURE, name, off, on)

val FEATURES: List<Feature> = listOf(
    Feature(
        "services", R.string.feat_services, R.string.feat_services_hint,
        listOf(
            secure("enabled_accessibility_services", off = "", on = null),
            secure("accessibility_enabled"),
        ),
    ),
    Feature("shortcut", R.string.feat_shortcut, 0, listOf(secure("accessibility_shortcut_enabled"))),
    Feature(
        "magnification", R.string.feat_magnification, 0,
        listOf(
            // Android 13+: 0 off, 1 full screen, 2 window. Older phones use the second key.
            secure("accessibility_magnification_mode"),
            secure("accessibility_display_magnification_enabled"),
        ),
    ),
    Feature("bold", R.string.feat_bold, 0, listOf(secure("accessibility_bold_text_enabled"))),
    Feature("contrast", R.string.feat_high_contrast, 0, listOf(secure("accessibility_high_text_contrast_enabled"))),
    Feature("inversion", R.string.feat_inversion, 0, listOf(secure("accessibility_display_inversion_enabled"))),
    Feature("color", R.string.feat_color_correction, 0, listOf(secure("accessibility_display_daltonizer_enabled"))),
    Feature("captions", R.string.feat_captions, 0, listOf(secure("accessibility_captioning_enabled"))),
    Feature("autoclick", R.string.feat_autoclick, 0, listOf(secure("accessibility_autoclick_enabled"))),
    Feature(
        "timeout", R.string.feat_timeout, 0,
        listOf(
            secure("accessibility_interactive_ui_timeout_ms", off = "0", on = "60000"),
            secure("accessibility_non_interactive_ui_timeout_ms", off = "0", on = "60000"),
        ),
    ),
    Feature("mono", R.string.feat_mono, 0, listOf(secure("master_mono"))),
    Feature("balance", R.string.feat_balance, 0, listOf(secure("master_balance", off = "0.0", on = null))),
    Feature(
        "animations", R.string.feat_animations, 0,
        listOf(
            SettingKey(Table.GLOBAL, "window_animation_scale", offValue = "1.0", onValue = "0.0"),
            SettingKey(Table.GLOBAL, "transition_animation_scale", offValue = "1.0", onValue = "0.0"),
            SettingKey(Table.GLOBAL, "animator_duration_scale", offValue = "1.0", onValue = "0.0"),
        ),
    ),
    Feature(
        "font", R.string.feat_font, 0,
        listOf(SettingKey(Table.SYSTEM, "font_scale", offValue = "1.0", onValue = "1.3")),
    ),
    Feature(
        "display", R.string.feat_display_size, 0,
        listOf(secure("display_density_forced", off = "0", on = null)),
    ),
)

val ALL_KEYS: List<SettingKey> = FEATURES.flatMap { it.keys }
