package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "karya_preferences")

enum class ResponseStyle(val label: String, val subtitle: String, val directive: String) {
    NORMAL(
        label = "Normal",
        subtitle = "Seimbang, hangat & jelas",
        directive = ""
    ),
    CONCISE(
        label = "Ringkas",
        subtitle = "Padat, langsung ke inti & kode",
        directive = "[GAYA JAWABAN: RINGKAS] Jawab super padat, langsung ke solusi atau kode inti tanpa basa-basi panjang."
    ),
    EXPLANATORY(
        label = "Edukatif",
        subtitle = "Penjelasan mendalam ala mentor",
        directive = "[GAYA JAWABAN: EDUKATIF] Jelaskan konsep, alasan desain, dan langkah kerja secara runtut dan mudah dipahami seperti mentor senior."
    ),
    FORMAL(
        label = "Profesional",
        subtitle = "Terstruktur, rapi & teknis",
        directive = "[GAYA JAWABAN: PROFESIONAL] Gunakan tata bahasa formal, struktur poin yang rapi, dan terminologi rekayasa perangkat lunak yang presisi."
    )
}

data class LocalSessionProfile(
    val active: Boolean = false,
    val displayName: String = "",
    val email: String = ""
)

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val localActiveKey = booleanPreferencesKey("local_session_active")
    private val localNameKey = stringPreferencesKey("local_session_name")
    private val localEmailKey = stringPreferencesKey("local_session_email")
    private val responseStyleKey = stringPreferencesKey("claude_response_style")
    private val customInstructionsKey = stringPreferencesKey("claude_custom_instructions")

    val themePreference: Flow<ThemePreference> = context.themeDataStore.data.map { prefs ->
        when (prefs[themeKey]) {
            ThemePreference.LIGHT.name -> ThemePreference.LIGHT
            ThemePreference.DARK.name -> ThemePreference.DARK
            else -> ThemePreference.SYSTEM
        }
    }

    val localSession: Flow<LocalSessionProfile> = context.themeDataStore.data.map { prefs ->
        LocalSessionProfile(
            active = prefs[localActiveKey] == true,
            displayName = prefs[localNameKey].orEmpty(),
            email = prefs[localEmailKey].orEmpty()
        )
    }

    val responseStyle: Flow<ResponseStyle> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[responseStyleKey]
        ResponseStyle.entries.firstOrNull { it.name == raw } ?: ResponseStyle.NORMAL
    }

    val customInstructions: Flow<String> = context.themeDataStore.data.map { prefs ->
        prefs[customInstructionsKey].orEmpty()
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = preference.name
        }
    }

    suspend fun setLocalSession(displayName: String, email: String) {
        context.themeDataStore.edit { prefs ->
            prefs[localActiveKey] = true
            prefs[localNameKey] = displayName.trim()
            prefs[localEmailKey] = email.trim()
        }
    }

    suspend fun clearLocalSession() {
        context.themeDataStore.edit { prefs ->
            prefs[localActiveKey] = false
            prefs.remove(localNameKey)
            prefs.remove(localEmailKey)
        }
    }

    suspend fun setResponseStyle(style: ResponseStyle) {
        context.themeDataStore.edit { prefs ->
            prefs[responseStyleKey] = style.name
        }
    }

    suspend fun setCustomInstructions(instructions: String) {
        context.themeDataStore.edit { prefs ->
            val trimmed = instructions.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(customInstructionsKey)
            } else {
                prefs[customInstructionsKey] = trimmed.take(1500)
            }
        }
    }
}
