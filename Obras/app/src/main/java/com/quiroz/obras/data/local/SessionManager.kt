package com.quiroz.obras.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.quiroz.obras.data.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "obras_session_prefs")

class SessionManager(private val context: Context) {
    companion object {
        private val KEY_SELECTED_OBRA_ID = stringPreferencesKey("selected_obra_id")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // "SYSTEM", "LIGHT", "DARK"
        private val KEY_CACHED_ROLE = stringPreferencesKey("cached_role")
    }

    val selectedObraIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_SELECTED_OBRA_ID]
    }

    val themeModeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE] ?: "SYSTEM"
    }

    val cachedRoleFlow: Flow<UserRole?> = context.dataStore.data.map { prefs ->
        prefs[KEY_CACHED_ROLE]?.let {
            runCatching { UserRole.valueOf(it) }.getOrNull()
        }
    }

    suspend fun setSelectedObraId(id: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SELECTED_OBRA_ID] = id
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode
        }
    }

    suspend fun setCachedRole(role: UserRole?) {
        context.dataStore.edit { prefs ->
            if (role != null) {
                prefs[KEY_CACHED_ROLE] = role.name
            } else {
                prefs.remove(KEY_CACHED_ROLE)
            }
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_SELECTED_OBRA_ID)
            prefs.remove(KEY_CACHED_ROLE)
        }
    }
}
