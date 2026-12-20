package com.dailymind.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

private val Context.tokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dailymind_auth_tokens"
)

data class StoredAuthTokens(
    val userId: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null
)

@Singleton
class AuthTokenStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dataStore = context.tokenDataStore

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    }

    @Volatile
    private var cachedTokens: StoredAuthTokens? = null

    fun currentTokensSync(): StoredAuthTokens {
        cachedTokens?.let { return it }
        return runBlocking {
            val prefs = dataStore.data.first()
            StoredAuthTokens(
                userId = prefs[Keys.USER_ID],
                accessToken = prefs[Keys.ACCESS_TOKEN],
                refreshToken = prefs[Keys.REFRESH_TOKEN]
            ).also { cachedTokens = it }
        }
    }

    val hasSessionFlow = dataStore.data.map { prefs ->
        !prefs[Keys.ACCESS_TOKEN].isNullOrBlank()
    }

    suspend fun saveTokens(userId: String?, accessToken: String, refreshToken: String) {
        val updated = StoredAuthTokens(
            userId = userId ?: cachedTokens?.userId,
            accessToken = accessToken,
            refreshToken = refreshToken
        )
        cachedTokens = updated
        dataStore.edit { prefs ->
            updated.userId?.let { prefs[Keys.USER_ID] = it }
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
        }
    }

    /** Drops the tokens but remembers which user they belonged to (see SessionManager). */
    suspend fun clearSession() {
        val userId = cachedTokens?.userId ?: currentTokensSync().userId
        cachedTokens = StoredAuthTokens(userId = userId)
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
        }
    }

    suspend fun clear() {
        cachedTokens = StoredAuthTokens()
        dataStore.edit { it.clear() }
    }
}
