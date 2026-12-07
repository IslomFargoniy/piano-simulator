package uz.simulator.piano.ui.signin

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import uz.simulator.piano.AppContainer
import uz.simulator.piano.BuildConfig
import uz.simulator.piano.R
import uz.simulator.piano.ui.components.BarButton
import uz.simulator.piano.ui.theme.PianoColors

/**
 * Ask Google for an ID token through the system account picker.
 *
 * @return null when the player closed the picker.
 */
private suspend fun requestGoogleIdToken(activity: Activity): String? {
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build())
        .build()

    val credential = try {
        CredentialManager.create(activity).getCredential(activity, request).credential
    } catch (_: GetCredentialCancellationException) {
        return null
    }

    check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "Unexpected credential type ${credential.type}"
    }

    return GoogleIdTokenCredential.createFrom(credential.data).idToken
}

private const val PRIVACY_URL = "https://piano.simulator.uz/privacy"

/** Screen 5 of the design: sign in with Google, or the profile once signed in. */
@Composable
fun SignInScreen(container: AppContainer, onClose: () -> Unit) {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val user by container.sessions.session.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    fun signIn() {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            error = R.string.sign_in_not_configured

            return
        }

        val host = activity ?: return

        scope.launch {
            busy = true
            error = null

            runCatching { requestGoogleIdToken(host) }
                .onSuccess { idToken ->
                    if (idToken != null) {
                        container.auth.signInWithGoogle(idToken)
                            .onSuccess { onClose() }
                            .onFailure { error = R.string.sign_in_failed }
                    }
                }
                .onFailure { error = R.string.sign_in_failed }

            busy = false
        }
    }

    fun deleteAccount() {
        confirmDelete = false

        scope.launch {
            busy = true
            error = if (container.auth.deleteAccount().isSuccess) R.string.account_deleted else R.string.delete_account_failed
            busy = false
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_account_title)) },
            text = { Text(stringResource(R.string.delete_account_body)) },
            confirmButton = {
                TextButton(onClick = ::deleteAccount) {
                    Text(stringResource(R.string.delete_account_confirm), color = PianoColors.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = PianoColors.Panel,
            titleContentColor = PianoColors.Text,
            textContentColor = PianoColors.Muted,
        )
    }

    Row(
        Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            KeysMark()
            Text(
                stringResource(R.string.sign_in_title),
                color = PianoColors.Text,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 36.sp,
            )
            Text(stringResource(R.string.sign_in_body), color = PianoColors.Muted, fontSize = 15.sp, lineHeight = 23.sp)
            Text(stringResource(R.string.sign_in_note), color = PianoColors.Muted, fontSize = 14.sp, lineHeight = 21.sp)
            Text(
                stringResource(R.string.privacy_policy),
                modifier = Modifier.clickable { uriHandler.openUri(PRIVACY_URL) },
                color = PianoColors.SkyText,
                fontSize = 14.sp,
                textDecoration = TextDecoration.Underline,
            )
        }

        Surface(
            modifier = Modifier.width(320.dp),
            shape = RoundedCornerShape(18.dp),
            color = PianoColors.Panel,
            contentColor = PianoColors.Text,
            border = BorderStroke(1.dp, PianoColors.Line),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val current = user

                if (current != null) {
                    Text(stringResource(R.string.signed_in_as), color = PianoColors.Muted, fontSize = 13.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(current.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(current.email, color = PianoColors.Muted, fontSize = 14.sp)
                    }
                    BarButton(onClick = onClose, modifier = Modifier.fillMaxWidth(), primary = true) {
                        Text(stringResource(R.string.back))
                    }
                    BarButton(
                        onClick = { scope.launch { container.auth.signOut() } },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                    ) {
                        Text(stringResource(R.string.sign_out))
                    }
                    if (busy) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp).align(Alignment.CenterHorizontally),
                            color = PianoColors.Red,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            stringResource(R.string.delete_account),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clickable { confirmDelete = true }
                                .padding(4.dp),
                            color = PianoColors.Red,
                            fontSize = 13.sp,
                        )
                    }
                    error?.let { message ->
                        Text(
                            stringResource(message),
                            modifier = Modifier.fillMaxWidth(),
                            color = PianoColors.Red,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    BarButton(onClick = ::signIn, modifier = Modifier.fillMaxWidth(), primary = true, enabled = !busy) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = PianoColors.Ground, strokeWidth = 2.dp)
                        } else {
                            Box(Modifier.size(24.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                Text("G", color = PianoColors.Dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text(stringResource(R.string.sign_in_google))
                    }
                    BarButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sign_in_later))
                    }

                    val message = error

                    Text(
                        stringResource(message ?: R.string.sign_in_privacy),
                        modifier = Modifier.fillMaxWidth(),
                        color = when (message) {
                            null -> PianoColors.Muted
                            R.string.account_deleted -> PianoColors.Emerald
                            else -> PianoColors.Red
                        },
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The small three-key mark from the design. */
@Composable
private fun KeysMark() {
    Surface(
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(14.dp),
        color = PianoColors.Panel,
        border = BorderStroke(1.dp, PianoColors.Line),
    ) {
        Row(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        ) {
            listOf(PianoColors.KeyWhite, PianoColors.Sky, PianoColors.KeyWhite).forEach { color ->
                Box(Modifier.width(10.dp).height(32.dp).background(color, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
            }
        }
    }
}
