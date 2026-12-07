package uz.simulator.piano.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.sessionDataStore by preferencesDataStore("session")

/** Who is signed in, with the API token that proves it. */
data class UserSession(val token: String, val name: String, val email: String)

/**
 * Keeps the sign-in across app restarts. The file lives in app-private
 * storage and is excluded from backups (allowBackup is off).
 */
class SessionStore(private val context: Context, scope: CoroutineScope) {
    val session: StateFlow<UserSession?> = context.sessionDataStore.data
        .map { preferences ->
            val token = preferences[TOKEN] ?: return@map null

            UserSession(token, preferences[NAME].orEmpty(), preferences[EMAIL].orEmpty())
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun save(session: UserSession) {
        context.sessionDataStore.edit { preferences ->
            preferences[TOKEN] = session.token
            preferences[NAME] = session.name
            preferences[EMAIL] = session.email
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { it.clear() }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val NAME = stringPreferencesKey("name")
        val EMAIL = stringPreferencesKey("email")
    }
}
