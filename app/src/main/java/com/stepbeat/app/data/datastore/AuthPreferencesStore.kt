package com.stepbeat.app.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "stepbeat_auth")

data class AuthState(
    val token: String = "",
    val userId: Long = 0L,
    val username: String = "",
    val nickname: String = "",
    val buddyCode: String = "",
    val serverBaseUrl: String = DEFAULT_SERVER_URL,
    val lastSyncedAtMillis: Long = 0L,
) {
    val isLoggedIn: Boolean get() = token.isNotBlank() && username.isNotBlank()

    companion object {
        // 默认指向公开体验服（Cloudflare HTTPS 代理）；可在登录页或设置页「服务器 Base URL」中随时切换为自建后端
        const val DEFAULT_SERVER_URL = "https://beat.peyjee.wang"
    }
}

class AuthPreferencesStore(private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_ID = longPreferencesKey("auth_user_id")
        val USERNAME = stringPreferencesKey("auth_username")
        val NICKNAME = stringPreferencesKey("auth_nickname")
        val BUDDY_CODE = stringPreferencesKey("auth_buddy_code")
        val SERVER_URL = stringPreferencesKey("auth_server_url")
        val LAST_SYNCED = longPreferencesKey("auth_last_synced")
    }

    val authStateFlow: Flow<AuthState> = context.authDataStore.data.map { prefs ->
        AuthState(
            token = prefs[Keys.TOKEN] ?: "",
            userId = prefs[Keys.USER_ID] ?: 0L,
            username = prefs[Keys.USERNAME] ?: "",
            nickname = prefs[Keys.NICKNAME] ?: "",
            buddyCode = prefs[Keys.BUDDY_CODE] ?: "",
            serverBaseUrl = prefs[Keys.SERVER_URL]?.takeIf { it.isNotBlank() } ?: AuthState.DEFAULT_SERVER_URL,
            lastSyncedAtMillis = prefs[Keys.LAST_SYNCED] ?: 0L,
        )
    }

    suspend fun current(): AuthState = authStateFlow.first()

    suspend fun saveSession(
        token: String,
        userId: Long,
        username: String,
        nickname: String,
        serverBaseUrl: String,
        buddyCode: String = "",
    ) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USERNAME] = username
            prefs[Keys.NICKNAME] = nickname
            if (buddyCode.isNotBlank()) prefs[Keys.BUDDY_CODE] = buddyCode
            prefs[Keys.SERVER_URL] = serverBaseUrl.trim().trimEnd('/')
        }
    }

    suspend fun updateServerBaseUrl(serverBaseUrl: String) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = serverBaseUrl.trim().trimEnd('/')
        }
    }

    suspend fun updateBuddyCode(code: String) {
        if (code.isBlank()) return
        context.authDataStore.edit { prefs -> prefs[Keys.BUDDY_CODE] = code }
    }

    suspend fun updateLastSynced(millis: Long) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED] = millis
        }
    }

    suspend fun clearSession() {
        context.authDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.NICKNAME)
            prefs.remove(Keys.LAST_SYNCED)
        }
    }
}
