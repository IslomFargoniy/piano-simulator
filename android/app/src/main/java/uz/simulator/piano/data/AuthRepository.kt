package uz.simulator.piano.data

import android.os.Build

class AuthRepository(private val api: PianoApi, private val sessions: SessionStore) {
    /** Exchange a Google ID token for the app's own API token and remember it. */
    suspend fun signInWithGoogle(idToken: String): Result<UserSession> = runCatching {
        val response = api.googleLogin(GoogleLoginRequest(idToken, deviceName = Build.MODEL))

        UserSession(response.token, response.user.name, response.user.email).also { sessions.save(it) }
    }

    /**
     * Delete the account on the server with all its results, then forget it here.
     * Fails (and keeps the sign-in) when the server could not be reached or refused.
     */
    suspend fun deleteAccount(): Result<Unit> = runCatching {
        val response = api.deleteAccount()

        check(response.isSuccessful) { "Account deletion failed with HTTP ${response.code()}" }
        sessions.clear()
    }

    /** Forget the sign-in here even if the server cannot be told (offline). */
    suspend fun signOut() {
        runCatching { api.logout() }
        sessions.clear()
    }
}
