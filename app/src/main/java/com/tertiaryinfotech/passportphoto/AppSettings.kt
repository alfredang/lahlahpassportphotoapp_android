package com.tertiaryinfotech.passportphoto

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The theme chosen in Settings. Light (LahLah Ember) unless the user picks another. */
enum class Appearance(val title: String) { LIGHT("Light"), DARK("Dark"), SYSTEM("System") }

/** The choices in Settings, kept on this device. */
class AppSettings(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("settings", Context.MODE_PRIVATE))

    private var appearanceState by mutableStateOf(
        Appearance.entries.firstOrNull { it.name == prefs.getString("appearance", null) } ?: Appearance.LIGHT
    )
    private var countryState by mutableStateOf(PhotoSpec.byId(prefs.getString("defaultCountry", null)))
    private var keepState by mutableStateOf(prefs.getBoolean("keepPhotos", true))

    var appearance: Appearance
        get() = appearanceState
        set(value) {
            appearanceState = value
            prefs.edit { putString("appearance", value.name) }
        }

    var defaultCountry: PhotoSpec
        get() = countryState
        set(value) {
            countryState = value
            prefs.edit { putString("defaultCountry", value.id) }
        }

    var keepPhotos: Boolean
        get() = keepState
        set(value) {
            keepState = value
            prefs.edit { putBoolean("keepPhotos", value) }
        }
}
